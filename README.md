# Hessible

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/app_icon.png" alt="Hessible app icon" width="160">
</p>

<p align="center">
  <a href="https://zapstore.dev/apps/com.circumspace.contactstr">
    <img src="https://zapstore.dev/images/get-it-on-zapstore.svg" alt="Get it on Zapstore" height="56">
  </a>
</p>

A privacy-first Android contacts app. Your contacts are encrypted end-to-end and stored on
Nostr relays — readable only with your key, syncable across devices, with no central server.

> Early work in progress.

## Screenshots

<table>
  <tr>
    <th width="33%">Contacts</th>
    <th width="33%">Contact details</th>
    <th width="33%">Add a contact</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/contacts.png" alt="Hessible contact list with search and QR scan" width="280"></td>
    <td align="center"><img src="docs/screenshots/contact-details.png" alt="Contact details in Hessible" width="280"></td>
    <td align="center"><img src="docs/screenshots/add-contact.png" alt="Add contact form in Hessible" width="280"></td>
  </tr>
  <tr>
    <th width="33%">Nostr-aware contacts</th>
    <th width="33%">Nostr profile search</th>
    <th width="33%">Scan a contact QR</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/nostr-contact.png" alt="Nostr-linked contact in Hessible" width="280"></td>
    <td align="center"><img src="docs/screenshots/nostr-search.png" alt="Searching for a Nostr profile while adding a contact" width="280"></td>
    <td align="center"><img src="docs/screenshots/scan.png" alt="Scanning a contact QR code inside Hessible" width="280"></td>
  </tr>
  <tr>
    <th width="33%">Settings</th>
    <th width="33%">Relays</th>
    <th width="33%">Appearance</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/settings.png" alt="Settings with relay status in Hessible" width="280"></td>
    <td align="center"><img src="docs/screenshots/relays.png" alt="Relay and photo server management in Hessible" width="280"></td>
    <td align="center"><img src="docs/screenshots/appearance.png" alt="Theme and contact photo shape settings in Hessible" width="280"></td>
  </tr>
</table>

## What it does

- **Encrypted everywhere** — each contact is a NIP-44-encrypted `kind:30078` event, replicated to
  every relay you enable. Encrypted at rest on-device too (Android Keystore).
- **System integration** — contacts sync into Android's contacts provider, so they show up in the
  Phone, Messaging, and Mail apps.
- **Relay management** — add/remove relays, mark them paid/self-hosted, and detect a local relay
  (e.g. Citrine) for durable on-device backup.
- **Nostr-aware** — search profiles by name, show avatars, verify NIP-05, highlight linked
  contacts, pin favorites.
- **Import from anywhere** — vCard files, pasted text, contact QR codes, and the contacts other
  apps keep on the phone (Samsung, SIM, Google), with optional auto-import of new ones.
- **Make it yours** — light, dark, or system theme, and a choice of shapes for contact photos.
- Sign-in with a local key (nsec) or an external signer (Amber/NIP-55).

## Build

Requires Android Studio with a recent AGP/Kotlin toolchain. Builds are production-only — the debug
variant is disabled, so `assemble`/`install` always target the signed release build.

```sh
./gradlew assembleRelease
```

Release signing is read from the `HESSIBLE_KEYSTORE_FILE`, `HESSIBLE_KEYSTORE_PASSWORD`,
`HESSIBLE_KEY_ALIAS`, and `HESSIBLE_KEY_PASSWORD` environment variables (the same ones CI uses).

## CI and releases

GitHub Actions runs lint, unit tests, and a release build for pushes and pull requests. A
SemVer tag matching `v*` creates a native GitHub release from a commit already merged into `main`,
using the curated notes in `RELEASE_NOTES.md`. Release tags require these repository secrets:

- `HESSIBLE_KEYSTORE_BASE64`
- `HESSIBLE_KEYSTORE_PASSWORD`
- `HESSIBLE_KEY_ALIAS`
- `HESSIBLE_KEY_PASSWORD`

The release job verifies the APK package, version, and signing certificate before publishing it.
Release signing certificate SHA-256:
`EC:82:BE:84:EA:62:1F:01:4B:9E:DE:7E:E5:B6:AF:D2:3B:03:95:EF:1C:FA:80:FE:3F:BE:39:CA:88:B8:75:E2`.

## App icon

Editable artwork and Android, macOS, and Linux exports live in
[branding/icons](branding/icons/README.md). See the [platform preview](branding/icons/preview.png).

## License

Apache License 2.0 — see [LICENSE](LICENSE). Copyright © hermeticvm.
