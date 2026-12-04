# Emergency places (Toplanma Alanları aracı)

`build.py` downloads open data and writes the files in
`app/src/main/assets/emergency_places/`. Each source has its own file, and that
source's license applies to that file.

```
python app/src/data/emergency_places/build.py
```

Python 3.9+ with only the standard library. Run it again to update the data,
then check the place counts it prints before you commit.

## Sources and licenses

| File | Source | License | Content |
|---|---|---|---|
| `izmir.json` | [İzmir Büyükşehir Belediyesi Açık Veri Portalı: Afet ve Acil Durum Toplanma Alanları](https://acikveri.bizizmir.com/dataset/afet-ve-acil-durum-toplanma-alanlari) | [İzmir BB Açık Veri Lisansı](https://acikveri.bizizmir.com/tr/license) (CC BY 4.0) | Official assembly areas in İzmir |
| `konya.json` | [Konya Büyükşehir Belediyesi Açık Veri Portalı: Toplanma Alanları](https://acikveri.konya.bel.tr/dataset/toplanma-alanlari) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | Official assembly areas in Konya |
| `osm.json` | © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors | [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) | Assembly points, hospitals, pharmacies, police and fire stations in Türkiye |

What the conditions mean for this project:

- **CC BY 4.0 (İzmir, Konya):** The app names the source and the license on the
  Sources screen of the tool. The data was changed. The changes are listed below
  and on the Sources screen.
- **ODbL (OpenStreetMap):** The app shows "© OpenStreetMap contributors" with a
  link to the license. `osm.json` is a derived database, so it stays under ODbL.
  Because it is in this public repository, it is available to everyone. Keep it
  in its own file and don't mix other sources into it.
- Neither source endorses this app. The data can contain errors. The app tells
  users to check the official AFAD lookup on e-Devlet.

### Changes made to the data

- Converted to one JSON format: `[category, latitude, longitude, name, address]`.
- Coordinates rounded to 5 decimals (about 1 m).
- İzmir: Capitalized names and addresses are written in title case. "1 NO LU
  AFET VE ACİL DURUM TOPLANMA ALANI" is shortened to "1 No'lu Toplanma Alanı".
  The neighbourhood, street, door number and district are combined into one
  address.
- Konya: Each area polygon is replaced by the center of its bounding box.
- OpenStreetMap: Only the name and address tags are kept. Ways use their center.
  Assembly points within 75 m of an official İzmir or Konya point are dropped as
  duplicates.

## Not used

- **AFAD / e-Devlet "Afet ve Acil Durum Toplanma Alanı Sorgulama"** is the only
  complete, official source (about 31,000 areas). It has no public API or
  download, and copying its data is not allowed. The app links to it instead:
  https://www.turkiye.gov.tr/afet-ve-acil-durum-yonetimi-acil-toplanma-alani-sorgulama
- **İBB (İstanbul):** The open data portal has no assembly area dataset.
