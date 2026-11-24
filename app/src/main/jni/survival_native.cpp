#include <jni.h>

#include <cstring>
#include <mutex>
#include <vector>

#include <android/log.h>
#include <ggml-backend.h>
#include <llama.h>

#define LOG_TAG "survival_native"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static llama_model *g_model = nullptr;
static llama_context *g_ctx = nullptr;
static std::mutex g_mutex;

extern "C" JNIEXPORT jboolean JNICALL
Java_com_richard_survival_native_NativeLib_loadBge(JNIEnv *env, jclass, jstring model_path)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return false;

    llama_backend_init();
    ggml_backend_load_all();

    auto mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path, mparams);
    if (!g_model) {
        LOGE("loadBge: failed to load %s", path);
        env->ReleaseStringUTFChars(model_path, path);
        return false;
    }

    auto cparams = llama_context_default_params();
    cparams.n_ctx = 64;
    cparams.embeddings = true;
    cparams.pooling_type = LLAMA_POOLING_TYPE_LAST;
    cparams.n_threads = 2;
    cparams.n_threads_batch = 2;
    g_ctx = llama_init_from_model(g_model, cparams);
    if (!g_ctx) {
        LOGE("loadBge: failed to create context");
        llama_model_free(g_model);
        g_model = nullptr;
        env->ReleaseStringUTFChars(model_path, path);
        return false;
    }

    LOGI("loadBge: loaded %s, n_embd=%d", path, llama_model_n_embd(g_model));
    env->ReleaseStringUTFChars(model_path, path);
    return true;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_richard_survival_native_NativeLib_bgeDimension(JNIEnv *, jclass)
{
    if (!g_model) return 0;
    return llama_model_n_embd(g_model);
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_richard_survival_native_NativeLib_embedQuery(JNIEnv *env, jclass, jstring text)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_ctx || !g_model) return nullptr;

    const char *s = env->GetStringUTFChars(text, nullptr);
    if (!s) return nullptr;
    const int text_len = (int)std::strlen(s);
    std::vector<llama_token> tokens(text_len + 2);
    const int n = llama_tokenize(
        llama_model_get_vocab(g_model), s, text_len, tokens.data(), (int)tokens.size(),
        true, false);
    env->ReleaseStringUTFChars(text, s);
    tokens.resize(n);
    if (n <= 0) return nullptr;

    llama_batch batch = llama_batch_init(1, 0, 1);
    batch.token[0] = tokens[0];
    batch.n_tokens = 1;
    batch.seq_id[0][0] = 0;
    batch.n_seq_id[0] = 1;
    batch.logits[0] = true;

    const int rc = llama_decode(g_ctx, batch);
    llama_batch_free(batch);
    if (rc != 0) {
        LOGE("embedQuery: llama_decode failed rc=%d", rc);
        return nullptr;
    }

    const float *emb = llama_get_embeddings_ith(g_ctx, 0);
    if (!emb) {
        LOGE("embedQuery: embeddings null");
        return nullptr;
    }
    const int n_embd = llama_model_n_embd(g_model);
    jfloatArray out = env->NewFloatArray(n_embd);
    env->SetFloatArrayRegion(out, 0, n_embd, emb);
    return out;
}

extern "C" JNIEXPORT void JNICALL
Java_com_richard_survival_native_NativeLib_generate(JNIEnv *env, jclass, jstring, jint, jobjectArray)
{
    // Phase 3: llama generation loop (see ai/LlamaEngine.kt).
    LOGI("generate: stub (Phase 3)");
}

extern "C" JNIEXPORT void JNICALL
Java_com_richard_survival_native_NativeLib_shutdown(JNIEnv *, jclass)
{
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_ctx) { llama_free(g_ctx); g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
    llama_backend_free();
}
