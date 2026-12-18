"""The regional map page for agronomists (FR7). It reads /api/v1/stats in the browser."""

MAP_HTML = """<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Карта болезней растений / Өсүмдүк ооруларынын картасы</title>
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
  body { margin: 0; font-family: system-ui, sans-serif; color: #222; }
  header { padding: 12px 16px; border-bottom: 1px solid #ddd; display: flex; gap: 16px; align-items: center; flex-wrap: wrap; }
  h1 { font-size: 18px; margin: 0; }
  #map { height: 60vh; }
  table { border-collapse: collapse; margin: 16px; font-size: 14px; }
  th, td { border: 1px solid #ccc; padding: 4px 10px; text-align: right; }
  th:first-child, td:first-child { text-align: left; }
  .note { color: #666; font-size: 13px; margin: 0 16px 16px; }
</style>
</head>
<body>
<header>
  <h1>Карта болезней растений / Өсүмдүк ооруларынын картасы</h1>
  <label>Период / Мөөнөт:
    <select id="days">
      <option value="7">7 дней / күн</option>
      <option value="30" selected>30 дней / күн</option>
      <option value="90">90 дней / күн</option>
    </select>
  </label>
  <span id="total"></span>
</header>
<div id="map"></div>
<table id="table"><thead><tr>
  <th>Регион / Аймак</th><th>Фитофтороз</th><th>Альтернариоз</th><th>Здоровые / Дени сак</th><th>Всего / Баары</th>
</tr></thead><tbody></tbody></table>
<p class="note">Данные анонимные: только регион, без фото, имени и точных координат.
Маалыматтар аноним: аймак гана, сүрөт, аты-жөнү жана так координаттар жок.</p>
<script>
const map = L.map('map').setView([41.3, 74.6], 6);
L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',
  { maxZoom: 10, attribution: '&copy; OpenStreetMap contributors' }).addTo(map);
let layer = L.layerGroup().addTo(map);
async function load() {
  const days = document.getElementById('days').value;
  const res = await fetch('/api/v1/stats?days=' + days);
  const data = await res.json();
  document.getElementById('total').textContent = 'Всего отчётов / Бардык билдирүүлөр: ' + data.total;
  layer.clearLayers();
  const tbody = document.querySelector('#table tbody');
  tbody.innerHTML = '';
  for (const r of data.regions) {
    const sick = r.by_class.late_blight + r.by_class.early_blight;
    if (r.total > 0) {
      L.circleMarker([r.lat, r.lon], {
        radius: 6 + Math.sqrt(r.total) * 3,
        color: sick > 0 ? '#c0392b' : '#2e7d32', weight: 1, fillOpacity: 0.45
      }).bindPopup('<b>' + r.name_ru + ' / ' + r.name_ky + '</b><br>' +
        'Фитофтороз: ' + r.by_class.late_blight + '<br>Альтернариоз: ' + r.by_class.early_blight +
        '<br>Здоровые: ' + r.by_class.healthy).addTo(layer);
    }
    const tr = document.createElement('tr');
    tr.innerHTML = '<td>' + r.name_ru + ' / ' + r.name_ky + '</td><td>' + r.by_class.late_blight +
      '</td><td>' + r.by_class.early_blight + '</td><td>' + r.by_class.healthy + '</td><td>' + r.total + '</td>';
    tbody.appendChild(tr);
  }
}
document.getElementById('days').addEventListener('change', load);
load();
setInterval(load, 5 * 60 * 1000);
</script>
</body>
</html>
"""
