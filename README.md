# Kobra Sleep

An app for putting an Anycubic Kobra 3 V2 printer (Rinkhals) to sleep,
waking it up, and previewing and touching its touchscreen from a phone,
a computer, and via Muse.

## How it works

- A small server, `printer/kobra_sleep.py`, runs on the printer (Rinkhals)
  on port **7130**.
- A phone/computer on the same Wi-Fi network or on Tailscale opens:
  - `http://PRINTER-IP:7130/` — a page with Wake up / Put to sleep buttons
  - Muse uses the printer's Tailscale address: `http://100.78.76.74:7130/`
- Commands:
  - `POST /sleep_off` — heaters off (M104/M140 S0), motors off (M84),
    fan off, screen backlight off (if the system allows it).
  - `POST /wake_on` — screen backlight on, buzzer beep, state "awake".
  - `GET /status` — current state: `awake` or `sleep`.
  - `GET /screen.png` — a PNG screenshot of the printer touchscreen
    (272x480), grabbed from the Rinkhals **Remote display** VNC server
    on port **5900**. The control page and both clients (Android and
    Electron) show it as a live preview refreshed every 2 seconds.
  - `POST /touch` — tap the printer touchscreen. JSON body
    `{"x": 0.5, "y": 0.5}` with normalized 0-1 coordinates (pixel
    coordinates also work). The server sends VNC pointer events
    (move, press, release) to the Remote display server, so tapping
    the preview in the app clicks the real printer screen.

## Printer screen preview and touch (Remote display, VNC 5900)

Since v1.1.0 the server can show you the printer's touchscreen, and
since v1.2.0 you can also touch it. It connects to the Rinkhals Remote
display app on `127.0.0.1:5900` with a tiny built-in VNC (RFB)
client — no extra dependencies — and serves the frame as
`GET /screen.png`. Screenshots are cached for 1.5 seconds, so several
viewers do not overload the printer. Tapping or clicking the preview
in the control page, the Android app, or the Electron app sends
`POST /touch` with the tap position, and the server forwards it to
the printer as VNC pointer events (move, press, release) — the real
touchscreen reacts as if you tapped it with a finger.

Requirement: the **Remote display** app must be enabled in Rinkhals
Manage apps on the printer. If it is off, `/screen.png` returns
`503` with a hint, and the clients show
"Printer screen unavailable - enable Remote display in Rinkhals
Manage apps".

## Important limitation

This is **sleep**, not power-off. A printer switched off at the power switch
has no network and no IP, so it cannot be woken over the internet —
no app can change that. For real power on/off you need a Wi-Fi smart plug.

In sleep mode the printer uses little power (mainly the electronics and
network), but it is still on and reachable over IP/Tailscale.

## Installing on the printer (Rinkhals)

Package: `kobra-sleep-rinkhals-app.zip` (the `kobra-sleep/` directory with
`app.json`, `app.sh`, `kobra_sleep.py`, and `.enabled`, so the app starts by
itself after a printer restart). Ready-made clients: `dist/kobra-sleep.apk`
(Android) and `dist/Kobra-Sleep-1.2.0-x86_64.AppImage` (Linux/Bazzite); both
have the printer's Tailscale address `100.78.76.74` pre-filled.

Once Oskar turns the printer on:
1. Copy the `kobra-sleep/` directory to `/useremain/home/rinkhals/apps/`
   on the printer (SSH/SCP over Tailscale), `chmod +x app.sh`.
2. Run `app.sh start` or restart the printer; check
   `GET http://100.78.76.74:7130/status` through the Tailscale proxy.
3. First test `POST /wake_on` (safe: screen + buzzer),
   then `POST /sleep_off` only while Oskar is watching the printer and can
   confirm whether the screen actually goes dark (the backlight is best-effort).

## How to build a Rinkhals app as a .swu file

This is how the `app-kobra-sleep-*.swu` files in the releases were built.

### 1. App structure

A directory named after the app (here `kobra-sleep/`), containing at minimum:

- `app.json` — manifest: name, version, description, dependencies
- `app.sh` — script with `start`, `stop`, `status`, and `version` actions
- the app files, here `kobra_sleep.py`

### 2. Installation package

Put the standard `update.sh` from the Rinkhals.Apps repository
(`build/` folder) and your app directory into a working directory.
Pack it all up:

```bash
tar -cf setup.tar .
gzip setup.tar
```

### 3. The .swu file

Put `setup.tar.gz` into an `update_swu` folder and zip it without
compression, with a password that depends on the printer model:

```bash
zip -0 -P MODEL_PASSWORD -r app-name.swu update_swu
```

The passwords for the models (K2P/K3, KS1, K3M) are in the `build/tools.sh`
script in the rinkhals-community/Rinkhals.Apps repository. Each model has a
different password, so a separate .swu is made for each model:

- `app-kobra-sleep-k2p-k3.swu` — Kobra 2 Pro / 3 / 3 V2
- `app-kobra-sleep-ks1.swu` — Kobra S1
- `app-kobra-sleep-k3m.swu` — Kobra 3 Max

### 4. Installing on the printer

Copy the .swu file to a FAT32 USB drive as `aGVscF9zb3Nf/update.swu`,
plug it into the powered-on printer with Rinkhals, wait for the beep,
and enable the app in Manage apps.
