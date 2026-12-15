# CLIP image encoder export

A one-off, development-machine step. It makes the one model file the AI edition bundles:
OpenAI's CLIP ViT-B/32 **image** encoder (code and weights are MIT-licensed), exported to ONNX
and quantised to int8. It is not a Gradle module and never ships; the app itself never downloads
anything.

Repeat it only when the model changes. If the cache is lost and you export again, the bytes may
differ from the first run: update the pin deliberately (step 5).

## Steps

1. Install Python (3.12 or 3.13; the pinned packages were exported with 3.13.7). Do not use the
   Microsoft Store stub.
2. Make a virtual environment and install the pinned packages (the clip package is fetched from
   GitHub at one pinned commit):

   ```
   py -3.13 -m venv .venv-clip
   .venv-clip\Scripts\python -m pip install -r tools\clip-export\requirements.txt
   ```

3. Run the export into the build cache's `models` folder (default `%USERPROFILE%\.photopher-build`,
   or whatever the Gradle property `photopher.buildCache` says):

   ```
   .venv-clip\Scripts\python tools\clip-export\export_image_encoder.py --out %USERPROFILE%\.photopher-build\models
   ```

   It downloads OpenAI's published weights once (the clip package checks their SHA-256), exports
   `clip-vit-b32-image-fp32.onnx`, quantises only `MatMul` and `Gemm` to
   `clip-vit-b32-image-int8.onnx`, opens the int8 file with ONNX Runtime, runs one batch, and
   prints the int8 file's size and SHA-256.
4. The fp32 file is only an intermediate and may be deleted.
5. Put the printed SHA-256 in the `sha256` of the model's entry in `licences/bundled-parts.json`,
   and the commit from `requirements.txt` in its `version`. The build (`prepareModel`) fails when
   the file is missing or differs from that pin.

## Versions

`onnxruntime` here must be the same minor version as the Java library
(`onnxruntime` in `gradle/libs.versions.toml`), so the file is checked with the engine that
will run it.

If the int8 session will not open, do not switch to another quantisation or to the fp32 or fp16
file: report it, because that changes the installer's size (an owner decision).
