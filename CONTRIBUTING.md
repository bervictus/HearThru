# Contributing to HearThru

Thank you for helping improve HearThru! Every contribution helps make headphone listening safer and more accessible.

## Reporting Bugs

Before opening an issue, please check if a similar issue already exists. When reporting a bug, include:

- HearThru version (shown in Settings > About & Privacy)
- Android version and device model
- Headset type (wired, Bluetooth A2DP/SCO, USB, BLE) and selected microphone source
- Steps to reproduce the issue and expected behavior

## Pull Requests

1. Fork the repository and create a branch from `main`.
2. Keep changes focused and respect the existing architecture and Industrial Minimalism design rules (no neon gradients, no unnecessary shadows, tabular monospace numbers on live metrics, thin monochrome `Icons.Outlined.*`).
3. Ensure HearThru stays **100% offline** (do not add `android.permission.INTERNET` or external tracking SDKs).
4. Run tests and lint locally before pushing:
   ```bash
   ./gradlew testDebugUnitTest lintDebug --no-daemon
   ```
5. Make sure all GitHub Actions CI checks pass on your pull request.

## Translations

HearThru supports 5 locales with strict key parity:

- `app/src/main/res/values/strings.xml` (English, default)
- `app/src/main/res/values-tr/strings.xml` (Turkish)
- `app/src/main/res/values-de/strings.xml` (German)
- `app/src/main/res/values-fr/strings.xml` (French)
- `app/src/main/res/values-es/strings.xml` (Spanish)

Guidelines:
- Keep string names identical across all 5 files.
- Escape apostrophes in XML (`\'`).
- Prefer short, direct wording without em-dashes.

## License

By contributing, you agree that your contributions will be licensed under the [GNU General Public License v3.0](LICENSE).
