import os
from pathlib import Path

from dotenv import load_dotenv
from sqlalchemy import create_engine
from sqlalchemy.orm import declarative_base, sessionmaker

_BACKEND_ENV = Path(__file__).resolve().parents[1] / ".env"
load_dotenv(dotenv_path=_BACKEND_ENV)

DATABASE_URL = os.getenv("PAYSAATHI_DATABASE_URL", "").strip()
if not DATABASE_URL:
    raise RuntimeError(
        "PAYSAATHI_DATABASE_URL environment variable is required. "
        "Copy backend/.env.example to backend/.env and configure your PostgreSQL connection URL."
    )

engine = create_engine(DATABASE_URL, pool_pre_ping=True, future=True)
SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)
Base = declarative_base()


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
