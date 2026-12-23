"""Gmail preko IMAP-a: poslednjih 15 nepročitanih (pošiljalac, naslov, isečak, starost).
Označavanje kao pročitano samo ako je gmail_allow_mark_read = true. Lozinka se nikad ne loguje.
imaplib/ssl/email se učitavaju lenjo (tek kad je Gmail podešen) zbog RAM budžeta."""
import logging
import re
import threading
import time

log = logging.getLogger("bento")
PERIOD = 10 * 60  # manje internet saobraćaja (IMAP + TLS rukovanje svaki put)
MAX = 15


def _dec(v):
    import email.header
    try:
        parts = email.header.decode_header(v or "")
        return "".join(p.decode(c or "utf-8", "replace") if isinstance(p, bytes) else p for p, c in parts).strip()
    except Exception:  # noqa: BLE001
        return (v or "").strip()


def _name(frm):
    frm = _dec(frm)
    n = frm.split("<")[0].strip().strip('"') if "<" in frm else frm
    return n or frm


def _snippet(raw):
    import quopri
    t = raw
    if b"=\r\n" in t or b"=3D" in t:
        try:
            t = quopri.decodestring(t)
        except Exception:  # noqa: BLE001
            pass
    s = t.decode("utf-8", "replace")
    s = re.sub(r"(?im)^(--[\w'()+,./:=?-]+|content-[\w-]+:.*|mime-version:.*)$", " ", s)
    s = re.sub(r"<style.*?</style>|<[^>]+>|&nbsp;|&\w+;", " ", s, flags=re.S | re.I)
    s = re.sub(r"\s+", " ", s).strip()
    return s[:150]


class Mail(threading.Thread):
    def __init__(self, cfg, allow_mark_read):
        super().__init__(daemon=True, name="mail")
        self.user = (cfg.get("user") or "").strip()
        self.pw = (cfg.get("app_password") or "").replace(" ", "")
        self.allow = bool(allow_mark_read)
        self.lock = threading.Lock()
        # "code" is the stable status the app translates; "status" stays as an English fallback text.
        configured = bool(self.user and self.pw)
        self.data = {"ok": False, "configured": configured, "allow_mark_read": self.allow,
                     "code": "connecting" if configured else "not_configured",
                     "status": "connecting…" if configured else "not set up"}

    def snapshot(self):
        with self.lock:
            return dict(self.data)

    def run(self):
        if not (self.user and self.pw):
            log.info("Gmail nije podešen (config.json -> gmail.app_password) - mejlovi preskočeni")
            return
        while True:
            self.fetch()
            time.sleep(PERIOD)

    def _connect(self, readonly=True):
        import imaplib
        m = imaplib.IMAP4_SSL("imap.gmail.com", 993, timeout=20)
        m.login(self.user, self.pw)
        m.select("INBOX", readonly=readonly)
        return m

    def fetch(self):
        import email
        import email.utils
        try:
            m = self._connect()
            try:
                typ, data = m.uid("search", None, "UNSEEN")
                uids = data[0].split() if typ == "OK" and data and data[0] else []
                items = []
                for uid in reversed(uids[-MAX:]):
                    typ, msg = m.uid("fetch", uid, "(BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE)] BODY.PEEK[TEXT]<0.1500>)")
                    if typ != "OK" or not msg:
                        continue
                    parts = [x for x in msg if isinstance(x, tuple)]
                    if not parts:
                        continue
                    hdr = email.message_from_bytes(parts[0][1])
                    body = parts[1][1] if len(parts) > 1 else b""
                    try:
                        ts = int(email.utils.parsedate_to_datetime(hdr.get("Date")).timestamp())
                    except Exception:  # noqa: BLE001
                        ts = 0
                    items.append({"uid": uid.decode(), "from": _name(hdr.get("From"))[:40],
                                  "subject": _dec(hdr.get("Subject"))[:100],  # empty: the app shows "(no subject)"
                                  "snippet": _snippet(body), "ts": ts})
            finally:
                try:
                    m.logout()
                except Exception:  # noqa: BLE001
                    pass
            with self.lock:
                self.data = {"ok": True, "configured": True, "allow_mark_read": self.allow, "code": "ok", "status": "ok",
                             "unread": len(uids), "items": items, "updated": int(time.time())}
        except Exception as e:  # noqa: BLE001
            name = type(e).__name__
            auth = "error" in name.lower() and "auth" in str(e).lower()
            code = "auth_failed" if auth else "error"
            status = "wrong app password or user" if auth else "error: " + name
            log.warning("Gmail: %s", name)
            with self.lock:
                self.data = dict(self.data, ok=False, code=code, status=status, error_type=name)

    def mark_seen(self, uid):
        if not self.allow:
            return False, "disabled (gmail_allow_mark_read=false)"
        if not re.fullmatch(r"\d{1,12}", uid or ""):
            return False, "invalid uid"
        try:
            m = self._connect(readonly=False)
            try:
                typ, _ = m.uid("store", uid, "+FLAGS", "(\\Seen)")
            finally:
                try:
                    m.logout()
                except Exception:  # noqa: BLE001
                    pass
            with self.lock:
                items = [i for i in self.data.get("items", []) if i.get("uid") != uid]
                self.data = dict(self.data, items=items, unread=max(0, self.data.get("unread", 1) - 1))
            return typ == "OK", "ok"
        except Exception as e:  # noqa: BLE001
            log.warning("Gmail mark_seen: %s", type(e).__name__)
            return False, type(e).__name__
