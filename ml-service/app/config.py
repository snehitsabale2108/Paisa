"""Settings for the ML service. Everything can be changed with environment variables."""
import os
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent.parent
MODEL_DIR = Path(os.getenv("PAISA_MODEL_DIR", BASE_DIR / "models"))
REPORT_DIR = BASE_DIR / "reports"
FONT_DIR = Path(__file__).resolve().parent / "fonts"

# Must be the same as PAISA_ML_KEY in the Spring Boot app.
INTERNAL_KEY = os.getenv("PAISA_ML_KEY", "paisa-local-ml-key")

MAX_FILE_BYTES = 10 * 1024 * 1024
