"""API tests. They run against SQLite by default, or against PostgreSQL if DATABASE_URL is set.

Run:  cd server && python -m pytest -q
"""
import os
from datetime import datetime, timedelta, timezone

os.environ.setdefault("DATABASE_URL", "sqlite:///./test_reports.db")
os.environ["RATE_LIMIT_PER_MINUTE"] = "5"

import pytest  # noqa: E402
from fastapi.testclient import TestClient  # noqa: E402

from app.db import Base, engine  # noqa: E402
from app.main import app, limiter  # noqa: E402


@pytest.fixture(autouse=True)
def clean_db():
    Base.metadata.drop_all(engine)
    Base.metadata.create_all(engine)
    limiter._hits.clear()
    yield


@pytest.fixture
def client():
    with TestClient(app) as c:
        yield c


def report(**over):
    r = {"crop": "potato", "disease_class": "late_blight", "confidence": 0.91, "region": "chui",
         "district": "Ysyk-Ata", "app_version": "1.0.0",
         "diagnosed_at": datetime.now(timezone.utc).isoformat()}
    r.update(over)
    return r


def test_health(client):
    assert client.get("/health").json() == {"status": "ok"}


def test_create_report(client):
    res = client.post("/api/v1/reports", json=report())
    assert res.status_code == 201
    assert res.json()["id"] == 1


def test_rejects_personal_data_fields(client):
    # FR6 / NFR5: a photo, a name or GPS coordinates must never be accepted
    for extra in ({"photo": "base64..."}, {"name": "Asan"}, {"lat": 42.8, "lon": 74.6}):
        res = client.post("/api/v1/reports", json=report(**extra))
        assert res.status_code == 422, extra


@pytest.mark.parametrize("field,value", [
    ("crop", "banana"), ("disease_class", "rust"), ("region", "almaty"),
    ("confidence", 1.5), ("confidence", -0.1), ("district", "x" * 61),
])
def test_rejects_invalid_values(client, field, value):
    assert client.post("/api/v1/reports", json=report(**{field: value})).status_code == 422


def test_rejects_future_date(client):
    future = (datetime.now(timezone.utc) + timedelta(days=2)).isoformat()
    assert client.post("/api/v1/reports", json=report(diagnosed_at=future)).status_code == 422


def test_rate_limit(client):
    codes = [client.post("/api/v1/reports", json=report()).status_code for _ in range(7)]
    assert codes[:5] == [201] * 5
    assert codes[5:] == [429, 429]


def test_stats_counts_by_region_and_class(client):
    for r in [report(), report(), report(disease_class="healthy"), report(region="osh", disease_class="early_blight")]:
        assert client.post("/api/v1/reports", json=r).status_code == 201
    data = client.get("/api/v1/stats?days=30").json()
    assert data["total"] == 4
    by = {r["region"]: r for r in data["regions"]}
    assert by["chui"]["by_class"] == {"early_blight": 0, "healthy": 1, "late_blight": 2}
    assert by["osh"]["total"] == 1
    assert by["naryn"]["total"] == 0
    assert len(data["regions"]) == 9


def test_stats_days_validation(client):
    assert client.get("/api/v1/stats?days=0").status_code == 422
    assert client.get("/api/v1/stats?days=400").status_code == 422


def test_map_page(client):
    res = client.get("/map")
    assert res.status_code == 200
    assert "leaflet" in res.text and "/api/v1/stats" in res.text
