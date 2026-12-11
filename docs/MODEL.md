# On-device model ("The Survivor")

The assistant screen runs a local Qwen3.5-2B checkpoint fine-tuned for survival guidance.
Inference happens in-process through llama.cpp (`app/src/main/jni/survival_native.cpp`).

## Source checkpoint

`E:\Output_Folder\The_Survivor` (Unsloth export, `Qwen3_5ForConditionalGeneration`):
`model.safetensors` (4.4 GB fp16, text + vision towers), `tokenizer.json`,
`chat_template.jinja`, `config.json`.

Only the text tower is used by the app.

## Converting to GGUF

From the repo root, with the pinned submodule checked out:

```powershell
python llama.cpp\convert_hf_to_gguf.py 'E:\Output_Folder\The_Survivor' `
  --outtype f16 `
  --outfile 'E:\Output_Folder\The_Survivor\gguf\the-survivor-f16.gguf'
```

The Qwen3.5 converter asserts on MTP layers that this checkpoint does not contain
(`mtp_num_hidden_layers` is absent and there are no `mtp.*` tensors). If the assertion
fires, relax it temporarily in `llama.cpp/conversion/qwen.py`, convert, then restore the
submodule with `git -C llama.cpp checkout -- conversion/qwen.py`.

## Quantizing

Q4_K_M gives a ~1.27 GB file (from 3.76 GB F16):

```powershell
llama-quantize.exe the-survivor-f16.gguf the-survivor-Q4_K_M.gguf Q4_K_M 8
```

Any llama.cpp build of the same generation can quantize the file; the app only needs
the resulting GGUF.

## How the app finds the model

`LlamaEngine` looks for `the-survivor.gguf` in:

1. `filesDir/models/` (normal location, filled from the bundled asset or an import), or
2. `getExternalFilesDir("models")` in **debug builds** - lets `adb push` a multi-GB file
   without root.

The in-app path is: Assistant -> **Import model** -> pick a `.gguf` file. It is copied
into app storage and loaded on the next question. When `assets/gguf/the-survivor.gguf`
is present (the default build), it is copied into app storage on first launch.

`SurvivalApplication` warms the model in a background thread at startup, so the first
question does not pay the load cost. Low-RAM devices skip the eager load and load on
demand instead. Android may still kill the process while the app is in the background;
the model is reloaded on the next launch.

For debug testing on a device:

```powershell
adb shell mkdir -p /sdcard/Android/data/com.richard.survival/files/models
adb push the-survivor-Q4_K_M.gguf /sdcard/Android/data/com.richard.survival/files/models/the-survivor.gguf
```

The GGUF is not committed to this repository (see `.gitignore`); provision
`app/src/main/assets/gguf/the-survivor.gguf` locally before building the bundled APK.
It is published as a GitHub Release asset (too large for normal git), so a fresh
checkout can fetch it with:

```powershell
python scripts/download_model.py   # verifies sha256 after download
```

## Runtime

- Context: 2048 tokens, up to 512 generated tokens per reply.
- Chat prompt comes from the GGUF's embedded chat template; reasoning blocks are
  stripped in the UI.
- Generation runs on a background dispatcher and streams into the chat; the Stop
  button cancels it.
- Load/context failures fall back to the deterministic offline knowledge answer.
