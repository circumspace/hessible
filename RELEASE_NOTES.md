Hessible 0.2.0 brings a refreshed Material 3 Expressive design, a simpler way to reach settings,
and new ways to bring contacts in from your phone.

### Highlights

- **Import from this phone:** copy the contacts other apps keep on the device (Samsung, SIM,
  Google and others) into Hessible. Pick which accounts to import from.
- **Auto-import:** optionally let Hessible pick up contacts that other apps add later, whenever
  Hessible is open. It only adds people Hessible doesn't have yet and never merges or overwrites.
- **New look:** grouped, rounded lists, a Call/Message/Email button bar on contact pages, the new
  Material loading indicator, and smoother back navigation with Android's predictive back gesture.
- **Contact photo shapes:** choose from eight shapes for contact photos and letter avatars.
- **Settings, reorganised:** tap your avatar in the search bar to open Settings. The side menu is
  gone; Settings groups import and export, relay status and management, appearance, About and
  Credits.
- **Relay status at a glance:** a coloured indicator shows how many relays are connected, and each
  relay can be switched off, marked paid or self-hosted, or removed from one menu.
- **In-app QR scanner:** scanning a contact QR code now happens inside the app, in your current
  orientation, with a flashlight toggle.

### Install

Download `hessible-v0.2.0.apk` below and install it on Android 8.0 or newer. It installs as an
update over earlier Hessible versions without removing app data. Android may ask you to allow
installs from the browser or file manager you used to open the APK. The accompanying `.sha256`
file can be used to verify the download.

Release signing certificate SHA-256:
`EC:82:BE:84:EA:62:1F:01:4B:9E:DE:7E:E5:B6:AF:D2:3B:03:95:EF:1C:FA:80:FE:3F:BE:39:CA:88:B8:75:E2`

### Please note

- This is an early preview. Back up your Nostr secret key before relying on Hessible as your only
  copy of important contacts.
- Importing from the phone needs the contacts permission. Hessible doesn't merge duplicates yet:
  someone already in Hessible under a different name gets a second entry.
- Relay availability and retention policies vary. Configure multiple relays, including a durable
  paid, self-hosted, or on-device relay when possible.
- Nostr deletion requests are advisory. Hessible remembers tombstones locally to hide stale copies,
  but a relay may retain previously published encrypted events.
- The APK continues to use the Android package ID `com.circumspace.contactstr`.
