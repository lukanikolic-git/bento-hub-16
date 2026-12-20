"""Gmail preko IMAP-a (samo čitanje): broj nepročitanih + poslednja 3 naslova. App-lozinka je u config.json."""
import email.header
import imaplib
import logging
import threading
import time

log = logging.getLogger("bento")
PERIOD = 3 * 60


def _dec(v):
    try:
        parts = email.header.decode_header(v or "")
        return "".join(p.decode(c or "utf-8", "replace") if isinstance(p, bytes) else p for p, c in parts).strip()
    except Exception:  # noqa: BLE001
        return (v or "").strip()


def _name(frm):
    frm = _dec(frm)
    if "<" in frm:
        n = frm.split("<")[0].strip().strip('"')
        return n or frm
    return frm


class Mail(threading.Thread):
    def __init__(self, cfg):
        super().__init__(daemon=True, name="mail")
        self.user = (cfg.get("user") or "").strip()
        self.pw = (cfg.get("app_password") or "").replace(" ", "")
        self.lock = threading.Lock()
        self.data = {"ok": False, "configured": bool(self.user and self.pw)}

    def snapshot(self):
        with self.lock:
            return dict(self.data)

    def run(self):
        if not (self.user and self.pw):
            log.info("Gmail nije podešen (config.json -> gmail) - mejlovi preskočeni")
            return
        while True:
            self.fetch()
            time.sleep(PERIOD)

    def fetch(self):
        try:
            m = imaplib.IMAP4_SSL("imap.gmail.com", 993, timeout=20)
            try:
                m.login(self.user, self.pw)
                m.select("INBOX", readonly=True)
                typ, data = m.search(None, "UNSEEN")
                ids = data[0].split() if typ == "OK" and data and data[0] else []
                items = []
                for i in reversed(ids[-3:]):
                    typ, msg = m.fetch(i, "(BODY.PEEK[HEADER.FIELDS (FROM SUBJECT)])")
                    if typ != "OK" or not msg or not isinstance(msg[0], tuple):
                        continue
                    hdr = email.message_from_bytes(msg[0][1])
                    items.append({"from": _name(hdr.get("From"))[:40], "subject": _dec(hdr.get("Subject"))[:90]})
            finally:
                try:
                    m.logout()
                except Exception:  # noqa: BLE001
                    pass
            with self.lock:
                self.data = {"ok": True, "configured": True, "unread": len(ids), "items": items,
                             "updated": int(time.time())}
        except Exception as e:  # noqa: BLE001
            log.warning("Gmail: %s", type(e).__name__)
            with self.lock:
                self.data = dict(self.data, ok=False, error=type(e).__name__)
