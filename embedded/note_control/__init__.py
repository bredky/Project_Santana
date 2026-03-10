"""Package marker for embedded.note_control.

This file intentionally avoids importing implementation symbols to prevent
circular imports when used by the FastAPI core. Modules should import the
specific submodules they need (e.g., `.string_tuning`, `.FreqToNote`).
"""
