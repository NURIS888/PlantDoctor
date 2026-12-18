# Model training

`potato_baseline.py` runs the experiment of thesis Section 3.6:

- **A** – train MobileNetV2 on PlantVillage potato images (lab), test on lab images
- **B** – test the same model on PlantDoc field photos
- **C** – fine-tune on half of the field photos, test on the other half
- convert to TensorFlow Lite (float32 and int8), measure size, accuracy and speed

Results are written to `OUT/results.json`.

## Settings (environment variables)
| Variable | Default | Meaning |
| --- | --- | --- |
| `WEIGHTS` | none | `imagenet` = start from pretrained weights (recommended) |
| `IMG` | 128 | input size in pixels (224 with pretrained weights) |
| `ALPHA` | 0.35 | MobileNetV2 width; smaller = smaller model |
| `EPOCHS`, `FT_EPOCHS` | 30, 10 | training and fine-tuning epochs |
| `PV`, `PD`, `OUT` | data/plantvillage/raw/color, data/plantdoc, out | folders |

## Run on Google Colab
Open `colab_pretrained_model.ipynb` in Colab, choose a T4 GPU, run all cells. It downloads the potato folders of both datasets from GitHub, trains with `WEIGHTS=imagenet IMG=224`, prints the results and downloads the new model for the app.

The first run in the thesis (Section 3.6) used `WEIGHTS` empty and `IMG=128` on a 2-core CPU.
