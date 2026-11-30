# Contribuir a SONDA

¡Gracias por tu interés en contribuir a **SONDA**!

## Reglas básicas

1. **Licencia:** Todas las contribuciones se publican bajo la licencia **GNU General Public License v3.0 (GPL-3.0)**. Consulta [`LICENSE`](LICENSE) y [`NOTICE.md`](NOTICE.md).
2. **Ramas:** Crea una rama descriptiva a partir de `main` (por ejemplo, `fix/miniplayer-contrast` o `feat/podcast-queue`).
3. **Commits:** Usa mensajes claros, concisos y en español o inglés consistente, describiendo el *qué* y el *por qué* del cambio (un cambio lógico por commit).
4. **Calidad y pruebas:**
   - Asegúrate de que `./gradlew assembleDebug` compile sin errores antes de abrir un Pull Request.
   - Si el cambio afecta a la interfaz, adjunta capturas de pantalla en el PR.
   - No incluyas archivos sensibles (`local.properties`, `.jks`, `.keystore`, tokens).

## Cómo abrir un Pull Request

1. Haz un fork del repositorio.
2. Crea tu rama (`git checkout -b feat/mi-mejora`).
3. Haz commit de tus cambios (`git commit -m "Añade mi mejora"`).
4. Sube tu rama (`git push origin feat/mi-mejora`) y abre el Pull Request explicando qué cambia y cómo probarlo.
