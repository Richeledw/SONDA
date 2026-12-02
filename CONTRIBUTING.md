# Contributing to SONDA

Thank you for your interest in contributing to **SONDA**!

## Basic Guidelines

1. **License:** All contributions are published under the **GNU General Public License v3.0 (GPL-3.0)**. See [`LICENSE`](LICENSE) and [`NOTICE.md`](NOTICE.md).
2. **Branches:** Create a descriptive branch from `main` (e.g., `fix/miniplayer-contrast` or `feat/podcast-queue`).
3. **Commits:** Use clear, concise commit messages in English describing *what* changed and *why* (one logical change per commit).
4. **Quality & testing:**
   - Ensure `./gradlew assembleDebug` builds without errors before opening a Pull Request.
   - If your change affects the UI, attach screenshots in the PR.
   - Never commit sensitive files (`local.properties`, `.jks`, `.keystore`, tokens).

## How to Open a Pull Request

1. Fork the repository.
2. Create your branch (`git checkout -b feat/my-improvement`).
3. Commit your changes (`git commit -m "Add my improvement"`).
4. Push your branch (`git push origin feat/my-improvement`) and open a Pull Request explaining what changed and how to test it.
