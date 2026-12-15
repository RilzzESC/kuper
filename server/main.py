
import os
import sqlite3
import secrets

from datetime import datetime, timezone
from typing import Optional

from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

DB_PATH = os.getenv("DB_PATH", "notifications.db")
API_TOKEN = os.getenv("DANA_API_TOKEN", "")

if not API_TOKEN:
    raise RuntimeError("DANA_API_TOKEN belum diatur")

app = FastAPI(title="DANA Notification API")


class Notification(BaseModel):
    source: str = "dana"
    package_name: str
    notification_key: str
    title: str = ""
    text: str = ""
    posted_at: str


def database():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn


def authenticate(authorization):
    expected = f"Bearer {API_TOKEN}"

    if not authorization or not secrets.compare_digest(
        authorization, expected
    ):
        raise HTTPException(401, "Unauthorized")


@app.on_event("startup")
def startup():
    with database() as conn:
        conn.execute("""
            CREATE TABLE IF NOT EXISTS notifications (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source TEXT,
                package_name TEXT,
                notification_key TEXT,
                title TEXT,
                body TEXT,
                posted_at TEXT,
                received_at TEXT,
                UNIQUE(notification_key, posted_at)
            )
        """)


@app.get("/health")
def health():
    return {"status": "online"}


@app.post("/api/notifications")
def receive(
    item: Notification,
    authorization: Optional[str] = Header(None)
):
    authenticate(authorization)

    if item.package_name != "id.dana":
        raise HTTPException(400, "Invalid package")

    with database() as conn:
        cursor = conn.execute("""
            INSERT OR IGNORE INTO notifications
            (
                source,
                package_name,
                notification_key,
                title,
                body,
                posted_at,
                received_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """, (
            item.source,
            item.package_name,
            item.notification_key,
            item.title,
            item.text,
            item.posted_at,
            datetime.now(timezone.utc).isoformat()
        ))

    return {
        "success": True,
        "inserted": cursor.rowcount == 1
    }


@app.get("/api/notifications")
def get_notifications(
    limit: int = 50,
    authorization: Optional[str] = Header(None)
):
    authenticate(authorization)

    limit = max(1, min(limit, 200))

    with database() as conn:
        rows = conn.execute("""
            SELECT * FROM notifications
            ORDER BY id DESC
            LIMIT ?
        """, (limit,)).fetchall()

    return {
        "total": len(rows),
        "data": [dict(row) for row in rows]
    }
