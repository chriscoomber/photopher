"""One-off export of OpenAI's CLIP ViT-B/32 image encoder to an int8 ONNX file.

Steps (see README.md):
  1. load OpenAI's published weights on the CPU;
  2. export the image encoder to fp32 ONNX;
  3. quantise only the MatMul and Gemm weights to int8 (the patch-embedding Conv stays fp32);
  4. open the int8 file with ONNX Runtime and run one random batch;
  5. print the int8 file's SHA-256.

Run:  python export_image_encoder.py --out <folder>
"""

import argparse
import hashlib
import sys
from pathlib import Path

import clip
import numpy
import onnxruntime
import torch
from onnxruntime.quantization import QuantType, quantize_dynamic

FP32_NAME = "clip-vit-b32-image-fp32.onnx"
INT8_NAME = "clip-vit-b32-image-int8.onnx"


def export_fp32(target: Path) -> None:
    # The package downloads OpenAI's weights once and checks their SHA-256.
    model, _ = clip.load("ViT-B/32", device="cpu", jit=False)
    visual = model.visual.float().eval()
    with torch.no_grad():
        # The TorchScript exporter (dynamo=False): the dynamic batch axis and node names are
        # the same ones the Java side expects.
        torch.onnx.export(
            visual,
            torch.randn(1, 3, 224, 224),
            str(target),
            input_names=["pixel_values"],
            output_names=["image_embedding"],
            dynamic_axes={"pixel_values": {0: "batch"}, "image_embedding": {0: "batch"}},
            opset_version=17,
            do_constant_folding=True,
            dynamo=False,
        )


def quantise(fp32: Path, int8: Path) -> None:
    # Only the transformer's matrix products. A dynamic ConvInteger kernel is missing from some
    # CPU builds of ONNX Runtime, so the patch-embedding Conv is left alone.
    quantize_dynamic(
        str(fp32),
        str(int8),
        weight_type=QuantType.QInt8,
        op_types_to_quantize=["MatMul", "Gemm"],
    )


def check_opens(int8: Path) -> None:
    session = onnxruntime.InferenceSession(str(int8), providers=["CPUExecutionProvider"])
    batch = numpy.random.rand(1, 3, 224, 224).astype(numpy.float32)
    (output,) = session.run(None, {"pixel_values": batch})
    if output.shape != (1, 512):
        sys.exit(f"Unexpected output shape {output.shape}, expected (1, 512)")


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as file:
        for block in iter(lambda: file.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--out", required=True, type=Path, help="folder for the exported files")
    out = parser.parse_args().out
    out.mkdir(parents=True, exist_ok=True)
    fp32, int8 = out / FP32_NAME, out / INT8_NAME

    export_fp32(fp32)
    quantise(fp32, int8)
    check_opens(int8)
    print(f"{INT8_NAME}  {int8.stat().st_size} bytes")
    print(f"sha256 {sha256_of(int8)}")


if __name__ == "__main__":
    main()
