"""Generates the Yahu icon theme.

Every icon is drawn on a 24px grid with thin, round strokes; straight corners are rounded off by smooth(). One element per icon
is drawn in the violet accent so the set reads as a family. Run from this folder: python generate.py
"""

import math
import os
import re

TEXT = "#F4F5F2"
ACCENT = "#A78BFA"
GOLD = "#C4B5FD"
DANGER = "#FF5A5F"

# name -> list of (path data, color, filled)
ICONS = {
    "new": [("M12 5v14M5 12h14", ACCENT, False)],
    "launch": [("M7 4l13 8-13 8z", ACCENT, True)],
    "kill": [("M6 6h12v12H6z", DANGER, True)],
    "settings": [("M3 7h9M18 7h3M3 17h3M12 17h9", TEXT, False), ("M15 4a3 3 0 1 0 0 6a3 3 0 1 0 0-6M9 14a3 3 0 1 0 0 6a3 3 0 1 0 0-6", ACCENT, False)],
    "instance-settings": [("M4 20h4L19 9l-4-4L4 16z", TEXT, False), ("M13 7l4 4", ACCENT, False)],
    "accounts": [("M12 3.5a4 4 0 1 0 0 8a4 4 0 1 0 0-8", TEXT, False), ("M4.5 20.5a7.5 6 0 0 1 15 0", ACCENT, False)],
    "noaccount": [("M11 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8M3.5 20.5a7.5 6 0 0 1 15 0", TEXT, False), ("M18 4l4 4M22 4l-4 4", DANGER, False)],
    "viewfolder": [("M3 6h7l2 2h9v11H3z", TEXT, False), ("M7 13h10", ACCENT, False)],
    "centralmods": [("M3 6h7l2 2h9v11H3z", TEXT, False), ("M10 11h4v4h-4z", ACCENT, True)],
    "help": [("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18", TEXT, False), ("M9.3 9.6a2.7 2.7 0 1 1 4 2.4c-.9.5-1.3 1-1.3 1.9", ACCENT, False), ("M12 16a1.2 1.2 0 1 0 0 2.4a1.2 1.2 0 1 0 0-2.4", ACCENT, True)],
    "about": [("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18", TEXT, False), ("M12 11.5v5", ACCENT, False), ("M12 6.8a1.2 1.2 0 1 0 0 2.4a1.2 1.2 0 1 0 0-2.4", ACCENT, True)],
    "bug": [("M8 8h8v11H8z", TEXT, False), ("M10 5h4v3h-4z", ACCENT, True), ("M4 10h4M16 10h4M4 15h4M16 15h4", TEXT, False)],
    "checkupdate": [("M19 12a7 7 0 1 1-2-5", TEXT, False), ("M18 3v5h-5", ACCENT, False)],
    "refresh": [("M19 12a7 7 0 1 1-2-5", TEXT, False), ("M18 3v5h-5", ACCENT, False)],
    "copy": [("M8 8h12v12H8z", TEXT, False), ("M4 16V4h12", ACCENT, False)],
    "delete": [("M4 6h16M9 6V3h6v3", TEXT, False), ("M6 6l1 15h10l1-15", TEXT, False), ("M10 10v7M14 10v7", DANGER, False)],
    "export": [("M4 14v6h16v-6", TEXT, False), ("M12 15V3M7 8l5-5 5 5", ACCENT, False)],
    "rename": [("M4 20h4L19 9l-4-4L4 16z", TEXT, False), ("M13 7l4 4", ACCENT, False), ("M12 20h8", ACCENT, False)],
    "shortcut": [("M4 4h16v16H4z", TEXT, False), ("M9 15l6-6M10 9h5v5", ACCENT, False)],
    "tag": [("M3 3h9l9 9-9 9-9-9z", TEXT, False), ("M7 7h3v3H7z", ACCENT, True)],
    "star": [("M12 3l2.6 5.6 6.2.7-4.6 4.2 1.3 6.1L12 16.5 6.5 19.6l1.3-6.1-4.6-4.2 6.2-.7z", GOLD, True)],
    "log": [("M5 3h14v18H5z", TEXT, False), ("M8 8h8M8 12h8M8 16h5", ACCENT, False)],
    "notes": [("M5 3h10l4 4v14H5z", TEXT, False), ("M8 11h8M8 15h6", ACCENT, False)],
    "news": [("M3 5h14v14H3z", TEXT, False), ("M17 9h4v10h-4", TEXT, False), ("M6 9h8M6 13h8M6 16h5", ACCENT, False)],
    "language": [("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18", TEXT, False), ("M3.5 12h17M12 3c-5 5-5 13 0 18M12 3c5 5 5 13 0 18", ACCENT, False)],
    "java": [("M5 10h12v6a4 4 0 0 1-4 4H9a4 4 0 0 1-4-4z", TEXT, False), ("M17 11h2v4h-2", TEXT, False), ("M9 3v4M13 3v4", ACCENT, False)],
    "proxy": [("M3 6h7v5H3zM14 13h7v5h-7z", TEXT, False), ("M10 8h4v7", ACCENT, False)],
    "server": [("M4 4h16v7H4zM4 13h16v7H4z", TEXT, False), ("M7 7h2v1H7zM7 16h2v1H7z", ACCENT, True)],
    "unknown_server": [("M4 4h16v7H4zM4 13h16v7H4z", TEXT, False), ("M15 7h2v1h-2zM15 16h2v1h-2z", DANGER, True)],
    "externaltools": [("M14 4l6 6-3 3-6-6zM11 7L3 15v6h6l8-8", TEXT, False), ("M3 21l5-5", ACCENT, False)],
    "custom-commands": [("M3 4h18v16H3z", TEXT, False), ("M7 9l3 3-3 3", ACCENT, False), ("M12 15h5", ACCENT, False)],
    "lock": [("M5 11h14v10H5z", TEXT, False), ("M8 11V6h8v5", TEXT, False), ("M11 14h2v4h-2z", ACCENT, True)],
    "unlock": [("M5 11h14v10H5z", TEXT, False), ("M8 11V6h8v1", TEXT, False), ("M11 14h2v4h-2z", ACCENT, True)],
    "worlds": [("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18", TEXT, False), ("M4 14l4-3 4 3 4-4 4 3", ACCENT, False)],
    "screenshots": [("M3 6h18v14H3z", TEXT, False), ("M8 3h8v3H8z", TEXT, False), ("M10 10h4v4h-4z", ACCENT, False)],
    "screenshot-placeholder": [("M3 6h18v14H3z", TEXT, False), ("M3 16l5-5 4 4 3-3 6 6", ACCENT, False)],
    "resourcepacks": [("M4 7l8-4 8 4-8 4z", ACCENT, False), ("M4 12l8 4 8-4M4 17l8 4 8-4", TEXT, False)],
    "datapacks": [("M4 4h16v16H4z", TEXT, False), ("M8 8h3v3H8zM13 13h3v3h-3z", ACCENT, True), ("M13 8h3v3h-3zM8 13h3v3H8z", TEXT, False)],
    "shaderpacks": [("M12 3l9 9-9 9-9-9z", TEXT, False), ("M12 7v10", ACCENT, False), ("M7 12h10", GOLD, False)],
    "loadermods": [("M4 9h6V4h4v5h6v6h-6v5h-4v-5H4z", TEXT, False), ("M10 10h4v4h-4z", ACCENT, True)],
    "coremods": [("M4 9h6V4h4v5h6v6h-6v5h-4v-5H4z", TEXT, False), ("M10 10h4v4h-4z", GOLD, True)],
    "appearance": [("M4 4h16v16H4z", TEXT, False), ("M4 4l16 16", ACCENT, False)],
    "cat": [("M5 9V4l4 3h6l4-3v5l1 4-3 7H7l-3-7z", TEXT, False), ("M9 12h1M14 12h1", ACCENT, False)],
    "launcher": [("M4 4h16v16H4z", TEXT, False), ("M8 7l3 4v6M16 7l-3 4", ACCENT, False)],
    "status-good": [("M5 5h14v14H5z", ACCENT, True), ("M8.5 12.5l2.5 2.5 4.5-5", "#0B0A12", False)],
    "status-yellow": [("M5 5h14v14H5z", GOLD, True), ("M11 8h2v5h-2zM11 15h2v2h-2z", "#0B0A12", True)],
    "status-bad": [("M5 5h14v14H5z", DANGER, True), ("M9 9l6 6M15 9l-6 6", "#0B0A12", False)],
    "status-running": [("M5 5h14v14H5z", ACCENT, True), ("M10 8.5l5 3.5-5 3.5z", "#0B0A12", True)],
    "discord": [("M4 6h16v10H10l-4 4v-4H4z", TEXT, False), ("M9 10h1M14 10h1", ACCENT, False)],
    "matrix": [("M4 4h3M4 4v16h3M20 4h-3M20 4v16h-3", TEXT, False), ("M9 9h6v6H9z", ACCENT, False)],
    # navigation rail
    "yahu-home": [("M3 11l9-8 9 8M5 9.5v11.5h14V9.5", TEXT, False), ("M12 15v6", ACCENT, False)],
    "yahu-host": [("M3.5 4h17v6.5h-17zM3.5 13.5h17v6.5h-17z", TEXT, False), ("M7 7.2h.01M7 16.8h.01M11 7.2h5M11 16.8h5", ACCENT, False)],
    "yahu-shop": [("M4.5 8h15l-1 13h-13z", TEXT, False), ("M8.5 11V7a3.5 3.5 0 0 1 7 0v4", ACCENT, False)],
    "yahu-search": [("M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13M15.5 15.5L20 20", TEXT, False)],
    "yahu-sort": [("M4 7h16M4 12h11M4 17h6", TEXT, False)],
    "reddit-alien": [("M5 10h14v9H5z", TEXT, False), ("M12 10V5h4", ACCENT, False), ("M9 14h1M14 14h1", ACCENT, False)],
}


def smooth(d, radius=2.2):
    """Rounds the corners of the straight-lined parts of a path; parts with curves stay as they are."""
    if re.search(r"[aAcCqQsStT]", d):
        return d
    subs, x, y, sx, sy = [], 0.0, 0.0, 0.0, 0.0
    for cmd, args in re.findall(r"([MmLlHhVvZz])([^MmLlHhVvZz]*)", d):
        n = [float(v) for v in re.findall(r"-?(?:\d+\.?\d*|\.\d+)", args)]
        if cmd in "Zz":
            subs[-1][1] = True
            x, y = sx, sy
            continue
        step = 1 if cmd in "HhVv" else 2
        for i in range(0, len(n), step):
            if cmd == "H":
                x = n[i]
            elif cmd == "h":
                x += n[i]
            elif cmd == "V":
                y = n[i]
            elif cmd == "v":
                y += n[i]
            elif cmd.isupper():
                x, y = n[i], n[i + 1]
            else:
                x, y = x + n[i], y + n[i + 1]
            if cmd in "Mm" and i == 0:
                subs.append([[], False])
                sx, sy = x, y
            subs[-1][0].append((x, y))
    out = []
    f = lambda p: f"{round(p[0], 2):g} {round(p[1], 2):g}"
    for pts, closed in subs:
        if closed and math.dist(pts[0], pts[-1]) < 0.01:
            pts = pts[:-1]
        count = len(pts)
        if count < 3:
            out.append("M" + "L".join(f(p) for p in pts))
            continue
        path = [] if closed else ["M" + f(pts[0])]
        for i in range(count) if closed else range(1, count - 1):
            a, b, c = pts[i - 1], pts[i], pts[(i + 1) % count]
            la, lc = math.dist(a, b), math.dist(b, c)
            k = min(radius, la / 2, lc / 2)
            p1 = (b[0] + (a[0] - b[0]) * k / la, b[1] + (a[1] - b[1]) * k / la)
            p2 = (b[0] + (c[0] - b[0]) * k / lc, b[1] + (c[1] - b[1]) * k / lc)
            path.append(("L" if path else "M") + f(p1) + "Q" + f(b) + " " + f(p2))
        path.append("z" if closed else "L" + f(pts[-1]))
        out.append("".join(path))
    return "".join(out)


def render(parts):
    out = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">']
    for d, color, filled in parts:
        d = smooth(d)
        if filled:
            out.append(f'<path d="{d}" fill="{color}"/>')
        else:
            out.append(f'<path d="{d}" fill="none" stroke="{color}" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>')
    out.append("</svg>\n")
    return "".join(out)


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    scalable = os.path.join(here, "scalable")
    os.makedirs(scalable, exist_ok=True)
    for name, parts in ICONS.items():
        with open(os.path.join(scalable, name + ".svg"), "w", newline="\n") as f:
            f.write(render(parts))

    with open(os.path.join(here, "index.theme"), "w", newline="\n") as f:
        f.write("[Icon Theme]\nName=Yahu\nComment=The Yahu Client icon set\nInherits=multimc\nDirectories=scalable\n\n"
                "[scalable]\nSize=48\nType=Scalable\nMinSize=16\nMaxSize=256\n")

    with open(os.path.join(here, "yahu_icons.qrc"), "w", newline="\n") as f:
        f.write('<!DOCTYPE RCC>\n<RCC version="1.0">\n    <qresource prefix="/icons/yahu">\n        <file>index.theme</file>\n')
        for name in sorted(ICONS):
            f.write(f"        <file>scalable/{name}.svg</file>\n")
        f.write("    </qresource>\n</RCC>\n")


if __name__ == "__main__":
    main()
