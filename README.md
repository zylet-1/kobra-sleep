# Kobra Sleep

Aplikacja do usypiania i budzenia drukarki Anycubic Kobra 3 V2 (Rinkhals)
z telefonu, komputera i przez Muse.

## Jak to działa

- Na drukarce (Rinkhals) działa mały serwer `printer/kobra_sleep.py` na porcie **7130**.
- Telefon/komputer w tej samej sieci Wi-Fi albo w Tailscale otwiera:
  - `http://IP-DRUKARKI:7130/` — strona z przyciskami Obudź / Uśpij
  - Muse używa adresu Tailscale drukarki: `http://100.78.76.74:7130/`
- Komendy:
  - `POST /sleep_off` — grzałki wyłączone (M104/M140 S0), silniki wyłączone (M84),
    wentylator wyłączony, podświetlenie ekranu wyłączone (jeśli system pozwoli).
  - `POST /wake_on` — podświetlenie ekranu włączone, sygnał buzzera, stan „awake”.
  - `GET /status` — aktualny stan: `awake` albo `sleep`.

## Ważne ograniczenie

To jest **sen**, a nie wyłączenie zasilania. Drukarka wyłączona przełącznikiem
zasilania nie ma sieci ani IP, więc nie da się jej obudzić przez internet —
żadna aplikacja tego nie zmieni. Do prawdziwego włączania/wyłączania zasilania
potrzebne jest inteligentne gniazdko (smart plug) sterowane przez Wi-Fi.

W trybie snu drukarka pobiera mało prądu (głównie elektronika i sieć),
ale nadal jest włączona i osiągalna przez IP/Tailscale.

## Instalacja na drukarce (Rinkhals)

Paczka: `kobra-sleep-rinkhals-app.zip` (katalog `kobra-sleep/` z `app.json`,
`app.sh`, `kobra_sleep.py` i `.enabled`, więc aplikacja startuje sama po
restarcie drukarki). Klienci gotowi: `dist/kobra-sleep.apk` (Android) i
`dist/Kobra-Sleep-1.0.0-x86_64.AppImage` (Linux/Bazzite); oba mają wstępnie
wpisany adres Tailscale drukarki `100.78.76.74`.

Gdy Oskar włączy drukarkę:
1. Skopiować katalog `kobra-sleep/` do `/useremain/home/rinkhals/apps/`
   na drukarce (SSH/SCP przez Tailscale), `chmod +x app.sh`.
2. Uruchomić `app.sh start` albo zrestartować drukarkę; sprawdzić
   `GET http://100.78.76.74:7130/status` przez proxy Tailscale.
3. Najpierw przetestować `POST /wake_on` (bezpieczne: ekran + buzzer),
   potem `POST /sleep_off` tylko gdy Oskar patrzy na drukarkę i potwierdzi,
   czy ekran faktycznie gaśnie (backlight jest best-effort).
