# MTG Token Printer

Print Magic: The Gathering tokens on a Bluetooth label printer from an Android phone.
Each token prints on one 50×80 mm label: name, dithered art, type line, rules text, a
big power/toughness box and the artist credit. You can also type in your own token.

The **Emblems** tab finds planeswalker emblems by the planeswalker's name ("elspeth" finds
Elspeth, Sun's Champion Emblem). They print like tokens, without the power/toughness box.

The **Copies** tab is for cards that make "a token that's a copy of" a creature "except"
something: pick the card from a grid of icons (searchable by name; The Jolly Balloon Man, Brenard, Preston, Ratadrabik of Urborg,
Kiki-Jiki, Twinflame, Feldon, Helm of the Host, The Scarab God, Nightmare Shepherd, Hofri,
Myrkul and more), search any creature, and the label is the token that card makes, written
from its Oracle text: new P/T, added or replaced types, keywords, abilities, and a reminder
for colour and when it leaves. The last card picked is remembered.

Double-faced cards and tokens (transform, modal, flip) show **Front / Back** on the detail
screen, and **Flip** on the voice bubble's card; each side prints with its own name, text,
P/T and art. "Back side of ..." or "... back" to the bubble starts on the back.

Tokens whose power/toughness is set by an ability (*/*, X/X, 1+*/1+*) open with Power and
Toughness fields, so the label prints the numbers they have right now; the rules text stays.
Any other token has an **Edit P/T** button for the same thing.

The **Momir** tab is for Momir Basic: pick a mana value (0–16) and it makes a token copy of a
random paper creature with that mana value (no Un-cards). There's no reroll: Back throws it away. **Commander** mode adds a turn counter (+1 turn, Reset, hold the
number to set it) that the mana value follows (turn 4 rolls a 4-drop, up to 16), keeps to
creatures legal in Commander, and notes the turn on each token in Printed recently. To the
bubble: "momir" rolls for this turn, "next turn" and "reset turns" move the counter.

The **voice bubble** (Settings → Voice bubble) is a mic button that floats over other apps,
so it sits on top of LifeTap during a game. Tap it and say a token: "two goblins", "treasure",
"elspeth emblem", "balloon llanowar elves", "brenard grizzly bears" or "preston llanowar elves". Add numbers for a * token
("ooze 4/4", with + and − buttons on the card), or say "momir 3" for a Momir roll (Print or
Cancel only). It uses the phone's own speech
recognition, finds the best match on Scryfall, and shows a small card with the label and a
**Print** button (Next shows the other matches, and the one you print becomes the first match
for that phrase next time). Printing runs in the background, so you never leave LifeTap.

This isn't part of the website. It lives here so the code sits with the rest of my projects.

```
android/   Kotlin + Jetpack Compose app: search, preview, copies, custom tokens, and
           printing straight to the printer over Bluetooth LE
pi/        the first version, which printed through the Kitchen Hub label server
```

## How it works

1. The app searches [Scryfall](https://scryfall.com/docs/api) for tokens and downloads the
   art (cached on the phone).
2. It draws the label at the printable size of the 50×80 mm roll (577×927 px, calibrated
   from a test print) in pure black and white, then places it on the printer's 640-px-wide
   bitmap.
3. It connects to the printer over Bluetooth LE and sends the same print sequence the
   Kitchen Hub uses (`Niimbot.kt`): density, label type, page setup, then one packet per
   image row, paced at 40 ms so the printer's buffer keeps up. Copies are printed by the
   printer from one send.
4. When it's done it disconnects, because the printer only takes one connection at a time.

Everything is free: Scryfall's API needs no key, and the APK is built by GitHub Actions and
installed directly (no Play Store).

## Pi routes (first version)

| Route | Does |
| --- | --- |
| `GET /tokens/health` | Checks the server and whether the 50×80 mm size is selected |
| `GET /tokens/search?q=goblin` | Searches Scryfall tokens |
| `POST /preview/token` | Returns the label as a PNG. Body: `{"id": "<scryfall id>"}` or `{"custom": {...}}` |
| `POST /print/token` | Queues a print. Body adds `"copies": 1-10`. Returns `{"job": "..."}` |
| `GET /print/token/<job>` | `{"state": "queued" \| "printing" \| "done" \| "failed", "error": ...}` |

Errors come back as `{"error": "<message for the user>"}`.

### Installing on the Pi

1. Copy `pi/token_printer/` next to `label_server.py`, and `pip install requests` if it's missing.
2. Back up `label_server.py`, then add the hookup from `pi/kitchen_hub_hookup.py`, filling in
   the three small adapter functions from the server's own job queue.
3. Restart the label service.

To undo it, remove those lines and restart again. Nothing else on the Pi changes.

### Tests

```bash
cd pi
pip install -r requirements.txt pytest
python -m pytest -q
```

## Android app

GitHub Actions builds the APK on every change in this folder
(`.github/workflows/token-printer.yml`). Changes on the `portfolio` branch also refresh
the **Token Printer (latest)** release, so the phone always downloads from the same link.

1. On the phone, open the release and download `token-printer.apk`.
2. Allow installs from the browser when Android asks, then install.
3. Turn the printer on, open Token Printer, pick a token and tap **Print**. Allow Bluetooth
   when Android asks. The first print finds the printer; later prints reuse it.

`android/app/debug.keystore` signs the APK with a fixed key, so each new build installs
over the last one. It's a debug key for this sideloaded app only.

To build it yourself, open `android/` in Android Studio, or run `./gradlew assembleDebug`.
`./gradlew testDebugUnitTest` checks the packet bytes against the Pi's working code.

If a label ever pauses mid-print, Settings → Print log shows the last print's row timings
(and can share them): a late row means the phone held it up, a slow write means Bluetooth.
