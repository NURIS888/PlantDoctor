# Plant Doctor – low-cost plant leaf disease detection

Bachelor thesis project, Ala-Too International University, Faculty of Engineering and Informatics.
Author: Nur Islam Kubanychbekov (COMSE-23). Supervisor: Tauheed Khan.

An Android app that recognises potato leaf diseases (early blight, late blight, healthy) from a photo, **on the phone and without internet**, and gives advice in Kyrgyz and Russian. With the user's consent it sends anonymous reports (disease, date, region; no photo, name or GPS) to a server that shows a regional disease map for agronomists.

```
plant-doctor/
├── android/   Kotlin app: camera, on-device TensorFlow Lite model, advice, history, reports
├── server/    FastAPI + PostgreSQL: report API, statistics, regional map, Docker setup
├── ml/        training script and Colab notebook for the model
└── docs/      notes for the thesis
```

## Quick start

| Part | How to run | Details |
| --- | --- | --- |
| Server | `cd server && pip install -r requirements.txt && uvicorn app.main:app --reload` | [server/DEPLOY.md](server/DEPLOY.md) |
| Server tests | `cd server && python -m pytest -q` (14 tests) | |
| Android app | Open `android/` in Android Studio, press Run | [android/README.md](android/README.md) |
| Model | Open `ml/colab_pretrained_model.ipynb` in Google Colab | [ml/README.md](ml/README.md) |

## How the parts map to the thesis

| Thesis | Where in the code |
| --- | --- |
| FR1 photo from camera or gallery | `android/.../MainActivity.kt` (`openCamera`, `openGallery`) |
| FR2 offline classification | `android/.../ml/DiseaseClassifier.kt` |
| FR3 confidence threshold 0.6 | `DiseaseClassifier.CONFIDENCE_THRESHOLD`, `UncertainScreen` |
| FR4 advice in Kyrgyz and Russian | `android/.../ui/Texts.kt` |
| FR5 local history | `android/.../data/Database.kt` (Room / SQLite) |
| FR6 anonymous reports | `android/.../work/ReportWorker.kt`, `server/app/schemas.py` (rejects any extra field) |
| FR7 regional map | `server/app/map_page.py`, `GET /map` |
| Section 3.6 experiment | `ml/potato_baseline.py` |
