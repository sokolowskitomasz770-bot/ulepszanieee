# TimeCode-Ulepsz

Dodatek do **TimeCode-MinestarSety** (Paper 1.21+, Java 21). Wymaga Vault + dowolnego pluginu ekonomii.

- `/ulepsz` (gracz) – GUI z poziomami ★10 → ★21, od najmniejszego do największego.
  Lewy klik = ulepsz części setu z ekwipunku, prawy klik = ulepsz miecz. Każde ulepszenie to +1 poziom.
- `/aulepsz` (admin, `ulepsz.admin`) – GUI cen. Lewy klik = cena części setu, prawy = cena miecza (wpisujesz na czacie, np. `25k`).
  `/aulepsz reload` – przeładowanie configu.

Ceny: miecz domyślnie 2.5x droższy niż część setu (config `generator`), ceny zapisują się w `config.yml` (`prices`).

Build: `mvn package` → `target/TimeCode-Ulepsz.jar` (albo GitHub Actions w `.github/workflows`).
