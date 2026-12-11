#include <jni.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

#include <android/log.h>
#include <ggml-backend.h>
#include <llama.h>

#define LOG_TAG "survival_native"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

// Embeddings and chat share the llama backend but not model/context state.
llama_model * g_emb_model = nullptr;
llama_context * g_emb_ctx = nullptr;
llama_model * g_llm_model = nullptr;
llama_context * g_llm_ctx = nullptr;

std::mutex g_mutex;
std::atomic<bool> g_cancel{false};
bool g_backend_initialized = false;

constexpr int32_t EMBED_N_CTX = 512;
constexpr int32_t LLM_N_CTX = 2048;
constexpr int32_t LLM_N_UBATCH = 512;
constexpr int32_t LLM_MAX_TOKENS = 512;

void ensureBackendInit() {
    if (!g_backend_initialized) {
        llama_backend_init();
        ggml_backend_load_all();
        g_backend_initialized = true;
    }
}

void freeEmbedLocked() {
    if (g_emb_ctx) {
        llama_free(g_emb_ctx);
        g_emb_ctx = nullptr;
    }
    if (g_emb_model) {
        llama_model_free(g_emb_model);
        g_emb_model = nullptr;
    }
}

void freeLlmLocked() {
    if (g_llm_ctx) {
        llama_free(g_llm_ctx);
        g_llm_ctx = nullptr;
    }
    if (g_llm_model) {
        llama_model_free(g_llm_model);
        g_llm_model = nullptr;
    }
}

int32_t workerThreads() {
    const unsigned hw = std::thread::hardware_concurrency();
    return static_cast<int32_t>(std::clamp(hw == 0 ? 4u : hw, 2u, 6u));
}

// Decode UTF-8 to UTF-16, keeping an incomplete trailing code point in `pending`
// (a token can split a multi-byte character). JNI strings are UTF-16, so this is
// both correct for emoji and safe for invalid bytes.
std::u16string drainUtf8(std::string & pending) {
    std::u16string out;
    size_t i = 0;
    while (i < pending.size()) {
        const unsigned char c = static_cast<unsigned char>(pending[i]);
        int len = 0;
        uint32_t cp = 0;
        if (c < 0x80) {
            len = 1;
            cp = c;
        } else if ((c & 0xE0) == 0xC0) {
            len = 2;
            cp = c & 0x1F;
        } else if ((c & 0xF0) == 0xE0) {
            len = 3;
            cp = c & 0x0F;
        } else if ((c & 0xF8) == 0xF0) {
            len = 4;
            cp = c & 0x07;
        } else {
            out.push_back(0xFFFD);
            ++i;
            continue;
        }
        if (i + static_cast<size_t>(len) > pending.size()) break; // incomplete tail
        bool valid = true;
        for (int k = 1; k < len; ++k) {
            const unsigned char cc = static_cast<unsigned char>(pending[i + k]);
            if ((cc & 0xC0) != 0x80) {
                valid = false;
                break;
            }
            cp = (cp << 6) | (cc & 0x3F);
        }
        if (!valid || cp > 0x10FFFF || (cp >= 0xD800 && cp <= 0xDFFF)) {
            out.push_back(0xFFFD);
            ++i;
            continue;
        }
        if (cp <= 0xFFFF) {
            out.push_back(static_cast<char16_t>(cp));
        } else {
            cp -= 0x10000;
            out.push_back(static_cast<char16_t>(0xD800 + (cp >> 10)));
            out.push_back(static_cast<char16_t>(0xDC00 + (cp & 0x3FF)));
        }
        i += len;
    }
    pending.erase(0, i);
    return out;
}

void clearGenerationLocked() {
    if (g_llm_ctx) {
        llama_memory_clear(llama_get_memory(g_llm_ctx), true);
    }
}

} // namespace

// ---------------------------------------------------------------------------
// Embeddings (BGE)
// ---------------------------------------------------------------------------

extern "C" JNIEXPORT jboolean JNICALL
Java_com_richard_survival_native_NativeLib_nativeLoadBge(JNIEnv * env, jobject, jstring model_path)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!model_path) return false;
    const char * path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return false;

    ensureBackendInit();
    freeEmbedLocked();

    auto mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    g_emb_model = llama_model_load_from_file(path, mparams);
    if (!g_emb_model) {
        LOGE("loadBge: failed to load %s", path);
        env->ReleaseStringUTFChars(model_path, path);
        return false;
    }

    auto cparams = llama_context_default_params();
    cparams.n_ctx = EMBED_N_CTX;
    cparams.n_batch = EMBED_N_CTX;
    cparams.n_ubatch = EMBED_N_CTX;
    cparams.n_seq_max = 1;
    cparams.embeddings = true;
    cparams.pooling_type = LLAMA_POOLING_TYPE_CLS;
    cparams.n_threads = 2;
    cparams.n_threads_batch = 2;
    g_emb_ctx = llama_init_from_model(g_emb_model, cparams);
    if (!g_emb_ctx) {
        LOGE("loadBge: failed to create context");
        llama_model_free(g_emb_model);
        g_emb_model = nullptr;
        env->ReleaseStringUTFChars(model_path, path);
        return false;
    }

    LOGI("loadBge: loaded %s, n_embd=%d", path, llama_model_n_embd_out(g_emb_model));
    env->ReleaseStringUTFChars(model_path, path);
    return true;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_richard_survival_native_NativeLib_nativeBgeDimension(JNIEnv *, jobject)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_emb_model) return 0;
    return llama_model_n_embd_out(g_emb_model);
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_richard_survival_native_NativeLib_nativeEmbedQuery(JNIEnv * env, jobject, jstring text)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_emb_ctx || !g_emb_model || !text) return nullptr;

    const char * s = env->GetStringUTFChars(text, nullptr);
    if (!s) return nullptr;

    const auto * vocab = llama_model_get_vocab(g_emb_model);
    const int text_len = static_cast<int>(std::strlen(s));

    std::vector<llama_token> tokens(text_len + 3);
    int n = llama_tokenize(vocab, s, text_len, tokens.data(), static_cast<int>(tokens.size()), true, true);
    if (n < 0) {
        tokens.resize(-n);
        n = llama_tokenize(vocab, s, text_len, tokens.data(), static_cast<int>(tokens.size()), true, true);
    }
    env->ReleaseStringUTFChars(text, s);
    if (n <= 0) {
        LOGE("embedQuery: tokenization failed");
        return nullptr;
    }
    if (n > EMBED_N_CTX) {
        n = EMBED_N_CTX;
    }

    llama_batch_ext * batch = llama_batch_ext_init(g_emb_ctx);
    if (!batch) {
        LOGE("embedQuery: batch init failed");
        return nullptr;
    }
    for (int32_t i = 0; i < n; ++i) {
        const int32_t idx = llama_batch_ext_add_token(batch, 0, tokens[i]);
        if (idx < 0) {
            LOGE("embedQuery: add token failed at %d (%d)", i, idx);
            llama_batch_ext_free(batch);
            return nullptr;
        }
        const llama_pos pos = i;
        llama_batch_ext_set_pos(batch, idx, &pos);
        llama_batch_ext_set_output_logits(batch, idx, true);
    }

    llama_memory_clear(llama_get_memory(g_emb_ctx), true);
    const int rc = llama_process(g_emb_ctx, LLAMA_PROCESS_TYPE_DECODE, batch);
    llama_batch_ext_free(batch);
    if (rc < 0) {
        LOGE("embedQuery: llama_process failed rc=%d", rc);
        return nullptr;
    }

    const float * emb = llama_get_embeddings_seq(g_emb_ctx, 0);
    if (!emb) {
        emb = llama_get_embeddings_ith(g_emb_ctx, -1);
    }
    if (!emb) {
        LOGE("embedQuery: embeddings null");
        return nullptr;
    }

    const int32_t n_embd = llama_model_n_embd_out(g_emb_model);
    jfloatArray out = env->NewFloatArray(n_embd);
    if (!out) return nullptr;
    env->SetFloatArrayRegion(out, 0, n_embd, emb);
    return out;
}

// ---------------------------------------------------------------------------
// Chat generation
// ---------------------------------------------------------------------------

extern "C" JNIEXPORT jboolean JNICALL
Java_com_richard_survival_native_NativeLib_nativeLoadModel(JNIEnv * env, jobject, jstring model_path)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!model_path) return false;
    const char * path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return false;

    ensureBackendInit();
    freeLlmLocked();

    auto mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    g_llm_model = llama_model_load_from_file(path, mparams);
    if (!g_llm_model) {
        LOGE("loadModel: failed to load %s", path);
        env->ReleaseStringUTFChars(model_path, path);
        return false;
    }

    auto cparams = llama_context_default_params();
    cparams.n_ctx = LLM_N_CTX;
    cparams.n_batch = LLM_N_CTX;
    cparams.n_ubatch = LLM_N_UBATCH;
    cparams.n_seq_max = 1;
    cparams.n_threads = workerThreads();
    cparams.n_threads_batch = workerThreads();
    g_llm_ctx = llama_init_from_model(g_llm_model, cparams);
    if (!g_llm_ctx) {
        LOGE("loadModel: failed to create context");
        llama_model_free(g_llm_model);
        g_llm_model = nullptr;
        env->ReleaseStringUTFChars(model_path, path);
        return false;
    }

    LOGI("loadModel: loaded %s (n_ctx=%d)", path, llama_n_ctx(g_llm_ctx));
    env->ReleaseStringUTFChars(model_path, path);
    return true;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_richard_survival_native_NativeLib_nativeIsModelLoaded(JNIEnv *, jobject)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    return g_llm_ctx != nullptr;
}

extern "C" JNIEXPORT void JNICALL
Java_com_richard_survival_native_NativeLib_nativeUnloadModel(JNIEnv *, jobject)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    freeLlmLocked();
}

extern "C" JNIEXPORT void JNICALL
Java_com_richard_survival_native_NativeLib_nativeCancelGeneration(JNIEnv *, jobject)
{
    // Must not take g_mutex: generate() holds it for the whole stream.
    g_cancel.store(true);
}

extern "C" JNIEXPORT void JNICALL
Java_com_richard_survival_native_NativeLib_nativeGenerate(
        JNIEnv * env, jobject, jstring system_prompt, jobjectArray roles,
        jobjectArray contents, jint max_tokens, jobject callback)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_llm_ctx || !g_llm_model || !roles || !contents || !callback) {
        LOGE("generate: model not loaded or invalid arguments");
        return;
    }

    const jsize n_messages = env->GetArrayLength(contents);
    if (env->GetArrayLength(roles) != n_messages) {
        LOGE("generate: roles/contents length mismatch");
        return;
    }
    std::vector<std::string> role_store;
    std::vector<std::string> content_store;
    role_store.reserve(n_messages);
    content_store.reserve(n_messages);
    for (jsize i = 0; i < n_messages; ++i) {
        auto role = static_cast<jstring>(env->GetObjectArrayElement(roles, i));
        auto content = static_cast<jstring>(env->GetObjectArrayElement(contents, i));
        const char * role_chars = role ? env->GetStringUTFChars(role, nullptr) : nullptr;
        const char * content_chars = content ? env->GetStringUTFChars(content, nullptr) : nullptr;
        role_store.emplace_back(role_chars ? role_chars : "user");
        content_store.emplace_back(content_chars ? content_chars : "");
        if (role_chars) env->ReleaseStringUTFChars(role, role_chars);
        if (content_chars) env->ReleaseStringUTFChars(content, content_chars);
        if (role) env->DeleteLocalRef(role);
        if (content) env->DeleteLocalRef(content);
    }

    const char * system_chars = system_prompt ? env->GetStringUTFChars(system_prompt, nullptr) : nullptr;
    std::string system_text(system_chars ? system_chars : "");
    if (system_chars) env->ReleaseStringUTFChars(system_prompt, system_chars);

    // Build the prompt through the chat template embedded in the GGUF.
    std::vector<llama_chat_message> messages;
    if (!system_text.empty()) messages.push_back({"system", system_text.c_str()});
    for (jsize i = 0; i < n_messages; ++i) {
        messages.push_back({role_store[i].c_str(), content_store[i].c_str()});
    }

    std::string prompt;
    const char * tmpl = llama_model_chat_template(g_llm_model, nullptr);
    if (tmpl) {
        int32_t needed = llama_chat_apply_template(
            tmpl, messages.data(), messages.size(), true, nullptr, 0);
        if (needed > 0) {
            prompt.resize(needed);
            const int32_t written = llama_chat_apply_template(
                tmpl, messages.data(), messages.size(), true, prompt.data(), needed);
            if (written < 0) {
                prompt.clear();
            } else {
                prompt.resize(written);
            }
        }
    }
    if (prompt.empty()) {
        if (!system_text.empty()) prompt += "System: " + system_text + "\n";
        for (jsize i = 0; i < n_messages; ++i) {
            prompt += role_store[i] == "assistant" ? "Assistant: " : "User: ";
            prompt += content_store[i] + "\n";
        }
        prompt += "Assistant:";
    }

    const auto * vocab = llama_model_get_vocab(g_llm_model);
    const int n_ctx = static_cast<int>(llama_n_ctx(g_llm_ctx));

    std::vector<llama_token> tokens(prompt.size() + 8);
    int n_prompt = llama_tokenize(
        vocab, prompt.c_str(), static_cast<int>(prompt.size()),
        tokens.data(), static_cast<int>(tokens.size()), true, true);
    if (n_prompt < 0) {
        tokens.resize(-n_prompt);
        n_prompt = llama_tokenize(
            vocab, prompt.c_str(), static_cast<int>(prompt.size()),
            tokens.data(), static_cast<int>(tokens.size()), true, true);
    }
    if (n_prompt <= 0) {
        LOGE("generate: tokenization failed");
        return;
    }

    int n_predict = max_tokens > 0 ? std::min<int32_t>(max_tokens, LLM_MAX_TOKENS) : LLM_MAX_TOKENS;
    if (n_prompt + n_predict > n_ctx) {
        // Chat history can outgrow the window: drop the oldest tokens but always
        // keep room for at least a short answer.
        const int n_keep = std::max(64, n_ctx / 8);
        if (n_prompt > n_ctx - n_keep) {
            const int drop = n_prompt - (n_ctx - n_keep);
            tokens.erase(tokens.begin(), tokens.begin() + drop);
            n_prompt -= drop;
            LOGI("generate: dropped %d oldest prompt tokens", drop);
        }
        n_predict = std::min(n_predict, n_ctx - n_prompt);
    }
    if (n_predict <= 0 || n_prompt <= 0) {
        LOGE("generate: prompt too long (%d tokens, context %d)", n_prompt, n_ctx);
        return;
    }

    jclass callback_class = env->GetObjectClass(callback);
    jmethodID on_token = env->GetMethodID(callback_class, "onToken", "(Ljava/lang/String;)Z");
    env->DeleteLocalRef(callback_class);
    if (!on_token) {
        LOGE("generate: callback method missing");
        return;
    }

    g_cancel.store(false);
    clearGenerationLocked();

    const auto t_start = std::chrono::steady_clock::now();

    auto sparams = llama_sampler_chain_default_params();
    sparams.no_perf = true;
    llama_sampler * sampler = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(sampler, llama_sampler_init_penalties(
        llama_vocab_n_tokens(vocab), 64, 1.1f, 0.0f, 0.0f));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.95f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(42));

    llama_batch_ext * batch = llama_batch_ext_init(g_llm_ctx);
    if (!batch) {
        llama_sampler_free(sampler);
        return;
    }
    for (int32_t i = 0; i < n_prompt; ++i) {
        const int32_t idx = llama_batch_ext_add_token(batch, 0, tokens[i]);
        if (idx < 0) {
            LOGE("generate: add prompt token failed at %d", i);
            llama_batch_ext_free(batch);
            llama_sampler_free(sampler);
            return;
        }
        const llama_pos pos = i;
        llama_batch_ext_set_pos(batch, idx, &pos);
        if (i == n_prompt - 1) {
            llama_batch_ext_set_output_logits(batch, idx, true);
        }
    }
    int rc = llama_process(g_llm_ctx, LLAMA_PROCESS_TYPE_DECODE, batch);
    if (rc < 0) {
        LOGE("generate: prompt decode failed rc=%d", rc);
        llama_batch_ext_free(batch);
        llama_sampler_free(sampler);
        return;
    }
    const auto t_prompt = std::chrono::steady_clock::now();
    const auto prompt_ms =
        std::chrono::duration_cast<std::chrono::milliseconds>(t_prompt - t_start).count();

    int n_past = n_prompt;
    int n_generated = 0;
    std::string pending;
    bool keep_going = true;
    for (int i = 0; i < n_predict && keep_going && !g_cancel.load(); ++i) {
        const llama_token id = llama_sampler_sample(sampler, g_llm_ctx, -1);
        if (llama_vocab_is_eog(vocab, id)) break;

        char piece_buf[256];
        int piece_len = llama_token_to_piece(vocab, id, piece_buf, sizeof(piece_buf), 0, false);
        if (piece_len < 0) {
            std::vector<char> big(-piece_len);
            piece_len = llama_token_to_piece(vocab, id, big.data(), static_cast<int32_t>(big.size()), 0, false);
            if (piece_len > 0) pending.append(big.data(), piece_len);
        } else if (piece_len > 0) {
            pending.append(piece_buf, piece_len);
        }

        const std::u16string text = drainUtf8(pending);
        if (!text.empty()) {
            jstring piece = env->NewString(
                reinterpret_cast<const jchar *>(text.data()), static_cast<jsize>(text.size()));
            if (!piece) {
                keep_going = false;
            } else {
                const jboolean cont = env->CallBooleanMethod(callback, on_token, piece);
                env->DeleteLocalRef(piece);
                if (env->ExceptionCheck()) {
                    env->ExceptionClear();
                    keep_going = false;
                } else {
                    keep_going = cont == JNI_TRUE;
                }
            }
        }
        if (!keep_going) break;

        llama_batch_ext_clear(batch);
        const int32_t idx = llama_batch_ext_add_token(batch, 0, id);
        if (idx < 0) break;
        const llama_pos pos = n_past++;
        llama_batch_ext_set_pos(batch, idx, &pos);
        llama_batch_ext_set_output_logits(batch, idx, true);
        rc = llama_process(g_llm_ctx, LLAMA_PROCESS_TYPE_DECODE, batch);
        if (rc < 0) {
            LOGE("generate: token decode failed rc=%d", rc);
            break;
        }
        if (n_past >= n_ctx) break;
        ++n_generated;
    }

    const auto t_end = std::chrono::steady_clock::now();
    const auto gen_ms =
        std::chrono::duration_cast<std::chrono::milliseconds>(t_end - t_prompt).count();
    const double tok_per_s = gen_ms > 0 ? (n_generated * 1000.0 / gen_ms) : 0.0;
    LOGI("generate: prompt %d tok in %lld ms; %d tok in %lld ms (%.2f tok/s)",
         n_prompt, static_cast<long long>(prompt_ms), n_generated,
         static_cast<long long>(gen_ms), tok_per_s);

    llama_batch_ext_free(batch);
    llama_sampler_free(sampler);
    g_cancel.store(false);
}

// ---------------------------------------------------------------------------
// Lifecycle
// ---------------------------------------------------------------------------

extern "C" JNIEXPORT void JNICALL
Java_com_richard_survival_native_NativeLib_nativeShutdown(JNIEnv *, jobject)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    freeEmbedLocked();
    freeLlmLocked();
    if (g_backend_initialized) {
        llama_backend_free();
        g_backend_initialized = false;
    }
}
