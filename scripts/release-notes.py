"""Print the Markdown body for one Industrial Threshold release."""
import re
import sys
from pathlib import Path

version = sys.argv[1]
changelog = Path("CHANGELOG.md").read_text(encoding="utf-8")
sections = re.split(r"^# Industrial Threshold ([^\r\n]+)\r?$", changelog, flags=re.MULTILINE)
matches = [body.strip() for heading, body in zip(sections[1::2], sections[2::2]) if heading == version]
if len(matches) != 1 or not matches[0]:
    sys.exit(f"Expected one non-empty CHANGELOG.md section for {version}")
print(matches[0])
