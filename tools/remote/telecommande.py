"""
Télécommande de diapositives : le téléphone tourne les diapositives de l'ordinateur.

    python tools\\remote\\telecommande.py            (ou double-clic sur telecommande.cmd)

Le script affiche une adresse du type http://192.168.1.71:5600/?k=4821 : ouvrez-la sur le
téléphone, connecté au même Wi-Fi. Chaque bouton appuie sur une touche de l'ordinateur
(flèche droite, flèche gauche, B pour un écran noir), donc la présentation (PowerPoint,
PDF ou navigateur) doit être au premier plan, en plein écran.

Le code k change à chaque lancement : sans lui, personne d'autre sur le réseau ne peut
piloter l'ordinateur. Bibliothèque standard uniquement, Windows seulement.
"""
import ctypes
import http.server
import random
import socket
import sys
import urllib.parse

PORT = 5600
KEY = str(random.randint(1000, 9999))

# Virtual-key codes: right, left, B (black screen in PowerPoint), Escape.
KEYS = {'next': 0x27, 'prev': 0x25, 'black': 0x42, 'esc': 0x1B}
KEYEVENTF_KEYUP = 0x0002
EXTENDED = {0x25, 0x27}


def press(vk):
    flags = 0x0001 if vk in EXTENDED else 0  # KEYEVENTF_EXTENDEDKEY for arrows
    ctypes.windll.user32.keybd_event(vk, 0, flags, 0)
    ctypes.windll.user32.keybd_event(vk, 0, flags | KEYEVENTF_KEYUP, 0)


PAGE = """<!doctype html><html lang="fr"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=no">
<meta name="theme-color" content="#121A3A"><title>Télécommande</title>
<style>
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  html, body { margin: 0; height: 100%; background: #121A3A; color: #F6F7FB;
    font-family: system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif; }
  body { display: flex; flex-direction: column; padding: 16px; gap: 14px; user-select: none; }
  header { display: flex; justify-content: space-between; align-items: center; font-size: 15px; color: #C9D2EA; }
  #state { font-weight: 600; }
  button { border: 0; border-radius: 22px; font: 700 26px system-ui, sans-serif; color: #fff; touch-action: manipulation; }
  #next { flex: 3; background: #7C3AED; font-size: 34px; }
  #prev { flex: 1.3; background: #2563EB; }
  .row { display: flex; gap: 14px; flex: 0.6; }
  .row button { flex: 1; background: #2A3358; font-size: 20px; }
  button:active { filter: brightness(1.25); transform: scale(0.98); }
</style></head><body>
<header><span>EduNova+ · soutenance</span><span id="state">prêt</span></header>
<button id="next">Suivant ›</button>
<button id="prev">‹ Précédent</button>
<div class="row"><button id="black">Écran noir</button><button id="esc">Échap</button></div>
<script>
  const k = new URLSearchParams(location.search).get('k');
  const state = document.getElementById('state');
  async function send(a) {
    navigator.vibrate && navigator.vibrate(30);
    try {
      const r = await fetch('/press?a=' + a + '&k=' + k, { method: 'POST' });
      state.textContent = r.ok ? 'ok' : 'code refusé';
    } catch (e) { state.textContent = 'ordinateur injoignable'; }
  }
  for (const a of ['next', 'prev', 'black', 'esc'])
    document.getElementById(a).addEventListener('click', () => send(a));
</script></body></html>"""


class Handler(http.server.BaseHTTPRequestHandler):
    def _authorised(self):
        q = urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query)
        return q.get('k', [''])[0] == KEY, q

    def do_GET(self):
        ok, _ = self._authorised()
        if urllib.parse.urlparse(self.path).path != '/' or not ok:
            self.send_error(403, 'Code manquant ou incorrect')
            return
        body = PAGE.encode('utf-8')
        self.send_response(200)
        self.send_header('Content-Type', 'text/html; charset=utf-8')
        self.send_header('Content-Length', str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        ok, q = self._authorised()
        action = q.get('a', [''])[0]
        if urllib.parse.urlparse(self.path).path != '/press' or not ok or action not in KEYS:
            self.send_error(403)
            return
        press(KEYS[action])
        self.send_response(204)
        self.end_headers()

    def log_message(self, *args):
        pass


def lan_address():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(('8.8.8.8', 80))  # no packet is sent; this only picks the outgoing interface
        return s.getsockname()[0]
    except OSError:
        return '127.0.0.1'
    finally:
        s.close()


if __name__ == '__main__':
    if sys.platform != 'win32':
        sys.exit('Windows uniquement.')
    url = f'http://{lan_address()}:{PORT}/?k={KEY}'
    print('\n  Télécommande prête. Sur le téléphone (même Wi-Fi), ouvrez :\n')
    print('     ' + url + '\n')
    print('  Mettez ensuite la présentation au premier plan, en plein écran.')
    print('  Si le téléphone ne se connecte pas, autorisez le port une fois (PowerShell administrateur) :')
    print(f"     New-NetFirewallRule -DisplayName 'EduNova telecommande' -Direction Inbound -Protocol TCP -LocalPort {PORT} -Action Allow -Profile Any")
    print('\n  Ctrl+C pour arrêter.\n')
    http.server.ThreadingHTTPServer(('0.0.0.0', PORT), Handler).serve_forever()
