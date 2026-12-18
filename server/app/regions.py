"""Regions of Kyrgyzstan used for anonymous reports.

Only the region is stored, never exact coordinates. The coordinates below are
approximate region centres used to place one circle per region on the map.
"""

REGIONS = {
    "bishkek": {"name_ky": "Бишкек шаары", "name_ru": "г. Бишкек", "lat": 42.87, "lon": 74.59},
    "osh_city": {"name_ky": "Ош шаары", "name_ru": "г. Ош", "lat": 40.53, "lon": 72.80},
    "chui": {"name_ky": "Чүй облусу", "name_ru": "Чуйская область", "lat": 42.55, "lon": 74.30},
    "issyk_kul": {"name_ky": "Ысык-Көл облусу", "name_ru": "Иссык-Кульская область", "lat": 42.30, "lon": 77.80},
    "naryn": {"name_ky": "Нарын облусу", "name_ru": "Нарынская область", "lat": 41.40, "lon": 75.90},
    "talas": {"name_ky": "Талас облусу", "name_ru": "Таласская область", "lat": 42.30, "lon": 72.40},
    "jalal_abad": {"name_ky": "Жалал-Абад облусу", "name_ru": "Джалал-Абадская область", "lat": 41.50, "lon": 72.30},
    "osh": {"name_ky": "Ош облусу", "name_ru": "Ошская область", "lat": 40.20, "lon": 73.30},
    "batken": {"name_ky": "Баткен облусу", "name_ru": "Баткенская область", "lat": 39.90, "lon": 71.00},
}

CROPS = {"potato"}
DISEASE_CLASSES = {"early_blight", "late_blight", "healthy"}
