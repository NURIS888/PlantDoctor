"""Request and response formats of the API."""
from datetime import datetime, timedelta, timezone

from pydantic import BaseModel, ConfigDict, Field, field_validator

from .regions import CROPS, DISEASE_CLASSES, REGIONS


class ReportIn(BaseModel):
    # extra="forbid" rejects unknown fields, so a photo, name or GPS field can never be stored by mistake
    model_config = ConfigDict(extra="forbid")

    crop: str = Field(examples=["potato"])
    disease_class: str = Field(examples=["late_blight"])
    confidence: float = Field(ge=0.0, le=1.0)
    region: str = Field(examples=["chui"])
    district: str | None = Field(default=None, max_length=60)
    app_version: str = Field(max_length=20, examples=["1.0.0"])
    diagnosed_at: datetime

    @field_validator("crop")
    @classmethod
    def known_crop(cls, v: str) -> str:
        if v not in CROPS:
            raise ValueError(f"unknown crop, expected one of {sorted(CROPS)}")
        return v

    @field_validator("disease_class")
    @classmethod
    def known_class(cls, v: str) -> str:
        if v not in DISEASE_CLASSES:
            raise ValueError(f"unknown class, expected one of {sorted(DISEASE_CLASSES)}")
        return v

    @field_validator("region")
    @classmethod
    def known_region(cls, v: str) -> str:
        if v not in REGIONS:
            raise ValueError(f"unknown region, expected one of {sorted(REGIONS)}")
        return v

    @field_validator("diagnosed_at")
    @classmethod
    def not_in_future(cls, v: datetime) -> datetime:
        if v.tzinfo is None:
            v = v.replace(tzinfo=timezone.utc)
        if v > datetime.now(timezone.utc) + timedelta(hours=1):
            raise ValueError("diagnosed_at is in the future")
        return v


class ReportOut(BaseModel):
    id: int
    received_at: datetime


class RegionStat(BaseModel):
    region: str
    name_ky: str
    name_ru: str
    lat: float
    lon: float
    total: int
    by_class: dict[str, int]


class StatsOut(BaseModel):
    days: int
    total: int
    regions: list[RegionStat]
