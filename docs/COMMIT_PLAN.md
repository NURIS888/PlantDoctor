# Plan for your GitHub history

Your supervisor checks progress through the commit history (faculty guideline, Section 5). Add the code in small steps, on the days you really work on it, so the history shows how the project grew. Run and understand each part before you commit it: at the defense you must explain every file.

Create a new repository `plant-doctor` on GitHub, then:

```bash
git clone https://github.com/YOUR_GITHUB/plant-doctor.git
cd plant-doctor
```

| Step | Add these files | Check before committing | Commit message |
| --- | --- | --- | --- |
| 1 | `README.md`, `.gitignore`, `ml/potato_baseline.py`, `ml/README.md` | Read the script and its comments | Add first training experiment (Section 3.6) |
| 2 | `ml/colab_pretrained_model.ipynb` | Run it on Colab, save `results.json` | Add Colab notebook for pretrained model |
| 3 | `server/app/regions.py`, `db.py`, `schemas.py`, `__init__.py`, `requirements.txt` | `python -c "import app.schemas"` works | Add report data model and validation |
| 4 | `server/app/ratelimit.py`, `main.py`, `map_page.py` | `uvicorn app.main:app --reload`, open /docs | Add report API, statistics and map |
| 5 | `server/tests/` | `python -m pytest -q` → 14 passed | Add API tests |
| 6 | `server/Dockerfile`, `docker-compose.yml`, `.env.example`, `deploy/`, `DEPLOY.md` | Deploy on your VPS (DEPLOY.md) | Add Docker setup and deployment guide |
| 7 | `android/` Gradle files, `AndroidManifest.xml`, `res/` | Gradle sync succeeds | Create Android project |
| 8 | `android/.../ml/` and `assets/` | App builds | Add on-device classifier |
| 9 | `android/.../data/`, `ui/Texts.kt`, `MainActivity.kt`, `PlantDoctorApp.kt` | App runs on your phone | Add screens, history and settings |
| 10 | `android/.../work/ReportWorker.kt` | A report appears on /map | Add anonymous report upload |
| 11 | New `assets/model.tflite` from Colab | Results screen works | Update model to pretrained version |

For each step:
```bash
git add <the files of this step>
git commit -m "<message>"
git push
```

Every later change you make yourself (bug fixes, text changes after the agronomist's review, new screenshots) is its own commit with a clear message. Do not change commit dates.
