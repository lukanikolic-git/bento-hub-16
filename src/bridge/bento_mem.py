"""RAM merenje bez dodatnih paketa (Windows: GetProcessMemoryInfo)."""
import ctypes
import os
import platform


# Internet saobraćaj bridge-a (bajtovi preuzeti sa interneta danas); loguje se u bridge.log.
NET = {"day": "", "bytes": 0}


def net_add(n):
    import datetime as _dt
    d = _dt.date.today().isoformat()
    if NET["day"] != d:
        NET["day"], NET["bytes"] = d, 0
    NET["bytes"] += int(n)


def usage_mb():
    """(private_mb, working_set_mb) za ovaj proces. Task Manager 'Memory' ≈ private working set."""
    if platform.system() != "Windows":
        try:
            with open("/proc/self/status") as f:
                for line in f:
                    if line.startswith("VmRSS:"):
                        v = int(line.split()[1]) / 1024.0
                        return round(v, 1), round(v, 1)
        except OSError:
            pass
        return -1.0, -1.0

    class PMC(ctypes.Structure):
        _fields_ = [("cb", ctypes.c_ulong), ("PageFaultCount", ctypes.c_ulong),
                    ("PeakWorkingSetSize", ctypes.c_size_t), ("WorkingSetSize", ctypes.c_size_t),
                    ("QuotaPeakPagedPoolUsage", ctypes.c_size_t), ("QuotaPagedPoolUsage", ctypes.c_size_t),
                    ("QuotaPeakNonPagedPoolUsage", ctypes.c_size_t), ("QuotaNonPagedPoolUsage", ctypes.c_size_t),
                    ("PagefileUsage", ctypes.c_size_t), ("PeakPagefileUsage", ctypes.c_size_t),
                    ("PrivateUsage", ctypes.c_size_t)]

    pmc = PMC()
    pmc.cb = ctypes.sizeof(PMC)
    h = ctypes.windll.kernel32.OpenProcess(0x1000 | 0x0010, False, os.getpid())
    try:
        ok = ctypes.windll.psapi.GetProcessMemoryInfo(h, ctypes.byref(pmc), pmc.cb)
    finally:
        ctypes.windll.kernel32.CloseHandle(h)
    if not ok:
        return -1.0, -1.0
    mb = 1024.0 * 1024.0
    return round(pmc.PrivateUsage / mb, 1), round(pmc.WorkingSetSize / mb, 1)
