# Security Policy

## Reporting a Vulnerability

If you discover a security or privacy issue in HearThru (for example, unintended audio exposure, permission misuse, or local data leaks), please do **not** open a public issue with sensitive details.

Instead, please contact:
- **Email:** `berkeyilmaz.23@gmail.com` (replace with your active security contact email before publishing)
- Or use **GitHub Private Vulnerability Reporting** under the repository's **Security** tab.

Please include a clear description, affected version, device/Android details, and steps to reproduce.

## Security & Privacy Guarantees

- HearThru does not request `android.permission.INTERNET`.
- No audio is recorded, persisted, or transmitted off the device.
- Signing keys (`keystore/`, `*.jks`, `keystore.properties`) are strictly excluded from version control and never stored in CI/CD.
- Official release APKs published on GitHub Releases include SHA-256 checksums so users can verify binary integrity.
