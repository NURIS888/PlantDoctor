"""Plant Doctor server: receives anonymous disease reports and shows them on a regional map."""
import os
from contextlib import asynccontextmanager
from datetime import datetime, timedelta, timezone

from fastapi import Depends, FastAPI, HTTPException, Query, Request
from fastapi.responses import HTMLResponse
from sqlalchemy import func, select, text
from sqlalchemy.orm import Session

from .db import Report, get_session, init_db
from .map_page import MAP_HTML
from .ratelimit import RateLimiter
from .regions import DISEASE_CLASSES, REGIONS
from .schemas import RegionStat, ReportIn, ReportOut, StatsOut

RATE_LIMIT = int(os.environ.get("RATE_LIMIT_PER_MINUTE", "30"))
TRUST_PROXY = os.environ.get("TRUST_PROXY", "false").lower() == "true"  # true when behind Nginx
limiter = RateLimiter(RATE_LIMIT, 60)


@asynccontextmanager
async def lifespan(_: FastAPI):
    init_db()
    yield


app = FastAPI(title="Plant Doctor API", version="1.0.0", lifespan=lifespan)


def client_ip(request: Request) -> str:
    if TRUST_PROXY:
        fwd = request.headers.get("x-real-ip") or request.headers.get("x-forwarded-for", "").split(",")[0].strip()
        if fwd:
            return fwd
    return request.client.host if request.client else "unknown"


@app.get("/health")
def health(session: Session = Depends(get_session)):
    session.execute(text("SELECT 1"))
    return {"status": "ok"}


@app.post("/api/v1/reports", response_model=ReportOut, status_code=201)
def create_report(report: ReportIn, request: Request, session: Session = Depends(get_session)):
    if not limiter.allow(client_ip(request)):
        raise HTTPException(status_code=429, detail="Too many reports, try again in a minute")
    row = Report(**report.model_dump())
    session.add(row)
    session.commit()
    return ReportOut(id=row.id, received_at=row.received_at)


@app.get("/api/v1/stats", response_model=StatsOut)
def stats(days: int = Query(30, ge=1, le=365), session: Session = Depends(get_session)):
    since = datetime.now(timezone.utc) - timedelta(days=days)
    rows = session.execute(
        select(Report.region, Report.disease_class, func.count())
        .where(Report.received_at >= since)
        .group_by(Report.region, Report.disease_class)
    ).all()
    counts: dict[str, dict[str, int]] = {r: {c: 0 for c in sorted(DISEASE_CLASSES)} for r in REGIONS}
    for region, cls, n in rows:
        if region in counts and cls in counts[region]:
            counts[region][cls] = n
    regions = [RegionStat(region=r, total=sum(c.values()), by_class=c, **REGIONS[r]) for r, c in counts.items()]
    return StatsOut(days=days, total=sum(r.total for r in regions), regions=regions)


@app.get("/map", response_class=HTMLResponse)
def disease_map():
    return MAP_HTML
