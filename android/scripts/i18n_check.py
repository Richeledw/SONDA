import json
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES_DIR = os.path.join(ROOT, "app", "src", "main", "res")
SRC_DIR = os.path.join(ROOT, "app", "src", "main", "java", "com", "ytmrs", "android")
BASELINE_PATH = os.path.join(ROOT, "scripts", "i18n_baseline.json")

UI_PATTERNS = [
    re.compile(r'\bText\s*\(\s*"([^"\\]*(?:\\.[^"\\]*)*)"'),
    re.compile(r'\b(?:text|label|title|desc|subtitle|contentDescription|placeholder|confirmText|dismissText|emptyText|error)\s*=\s*"([^"\\]*(?:\\.[^"\\]*)*)"'),
    re.compile(r'Toast\.makeText\([^,]+,\s*"([^"\\]*(?:\\.[^"\\]*)*)"'),
    re.compile(r'showSnackbar\s*\(\s*"([^"\\]*(?:\\.[^"\\]*)*)"'),
    re.compile(r'setContent(?:Title|Text)\s*\(\s*"([^"\\]*(?:\\.[^"\\]*)*)"'),
    re.compile(r'NotificationChannel\([^,]+,\s*"([^"\\]*(?:\\.[^"\\]*)*)"'),
    re.compile(r'Intent\.EXTRA_(?:TEXT|SUBJECT)\s*,\s*"([^"\\]*(?:\\.[^"\\]*)*)"'),
]
IGNORE_RE = re.compile(r'^(?:https?://|com\.ytmrs|#[0-9a-fA-F]+|[A-Z0-9_]+|[a-z0-9_./:-]+|)$')


def parse_strings(path):
    root = ET.parse(path).getroot()
    strings = {}
    for el in root:
        if el.tag == "string":
            strings[el.attrib["name"]] = "".join(el.itertext())
    return strings


def placeholders(s):
    s = s.replace('%%', '')
    return sorted(re.findall(r'%(?:\d+\$)?[-+#0,(]*\d*(?:\.\d+)?[a-zA-Z]', s))


def scan_kotlin_literals():
    found = []
    for dirpath, _, filenames in os.walk(SRC_DIR):
        for fn in sorted(filenames):
            if not fn.endswith(".kt"):
                continue
            fp = os.path.join(dirpath, fn)
            rel = os.path.relpath(fp, SRC_DIR).replace("\\", "/")
            with open(fp, "r", encoding="utf-8") as f:
                for lineno, line in enumerate(f, 1):
                    s = line.strip()
                    if "Log." in s or "SondaLogBuffer." in s:
                        continue
                    for pat in UI_PATTERNS:
                        for m in pat.finditer(line):
                            val = m.group(1)
                            if not val.strip() or IGNORE_RE.match(val):
                                continue
                            if len(val) <= 2 and not val.isalpha():
                                continue
                            found.append((rel, lineno, val))
    return found


def main():
    if "--write-baseline" in sys.argv:
        items = [{"file": f, "text": t} for f, _, t in scan_kotlin_literals()]
        with open(BASELINE_PATH, "w", encoding="utf-8") as out:
            json.dump(items, out, ensure_ascii=False, indent=2)
        print(f"Wrote baseline with {len(items)} literals to {BASELINE_PATH}")
        return 0

    errors = []

    base = parse_strings(os.path.join(RES_DIR, "values", "strings.xml"))
    for loc in ["es", "de", "ja", "fr", "pt", "ru", "it"]:
        p = os.path.join(RES_DIR, f"values-{loc}", "strings.xml")
        if not os.path.exists(p):
            errors.append(f"Missing locale file: {p}")
            continue
        cur = parse_strings(p)
        missing = sorted(set(base) - set(cur))
        if missing:
            errors.append(f"values-{loc} missing keys: {missing}")
        for k in sorted(set(base) & set(cur)):
            if placeholders(base[k]) != placeholders(cur[k]):
                errors.append(f"values-{loc} placeholder mismatch for '{k}': base={placeholders(base[k])} vs {placeholders(cur[k])}")

    with open(BASELINE_PATH, "r", encoding="utf-8") as f:
        baseline = {(x["file"], x["text"]) for x in json.load(f)}

    for rel, lineno, val in scan_kotlin_literals():
        if (rel, val) not in baseline:
            errors.append(f"New hardcoded UI literal at {rel}:{lineno}: {val!r}")

    if errors:
        print("i18n verification FAILED:", file=sys.stderr)
        for e in errors:
            print("  -", e, file=sys.stderr)
        return 1

    print(f"i18n verification PASSED (7 locales synced, {len(baseline)} baseline literals).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
