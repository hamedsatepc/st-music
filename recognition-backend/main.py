import os
import httpx
from fastapi import FastAPI, File, HTTPException, UploadFile

app = FastAPI(title="ST Music Recognition API", version="1.0.0")

AUDD_URL = "https://api.audd.io/"
MAX_AUDIO_BYTES = 12 * 1024 * 1024

@app.get("/health")
async def health():
    return {"ok": True, "service": "st-music-recognition"}

@app.post("/recognize")
async def recognize(audio: UploadFile = File(...)):
    token = os.getenv("AUDD_API_TOKEN")
    if not token:
        raise HTTPException(status_code=503, detail="Recognition service is not configured")

    content_type = audio.content_type or "application/octet-stream"
    if not (content_type.startswith("audio/") or content_type == "application/octet-stream"):
        raise HTTPException(status_code=415, detail="Please upload an audio recording")

    data = await audio.read(MAX_AUDIO_BYTES + 1)
    if not data:
        raise HTTPException(status_code=400, detail="Audio file is empty")
    if len(data) > MAX_AUDIO_BYTES:
        raise HTTPException(status_code=413, detail="Audio file is too large")

    try:
        async with httpx.AsyncClient(timeout=45.0) as client:
            response = await client.post(
                AUDD_URL,
                data={"api_token": token, "return": "spotify,apple_music"},
                files={"file": (audio.filename or "sample.m4a", data, content_type)},
            )
            response.raise_for_status()
            payload = response.json()
    except httpx.TimeoutException:
        raise HTTPException(status_code=504, detail="Music recognition timed out")
    except (httpx.HTTPError, ValueError):
        raise HTTPException(status_code=502, detail="Music recognition provider is unavailable")

    if payload.get("status") != "success":
        raise HTTPException(status_code=502, detail="Music recognition provider returned an error")

    result = payload.get("result")
    if not result:
        return {"found": False, "message": "No matching track was found"}

    return {
        "found": True,
        "title": result.get("title"),
        "artist": result.get("artist"),
        "album": result.get("album"),
        "release_date": result.get("release_date"),
        "label": result.get("label"),
        "song_link": result.get("song_link"),
        "spotify": result.get("spotify"),
        "apple_music": result.get("apple_music"),
    }
