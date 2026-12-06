# ST Music Recognition API

This small FastAPI service keeps the AudD API token on the server. Never put the token in the Android app, source code, GitHub commits, or APK.

## Run locally

```bash
cd recognition-backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
export AUDD_API_TOKEN="YOUR_NEW_AUDD_TOKEN"
uvicorn main:app --host 0.0.0.0 --port 8000
```

Health check: `GET /health`

Recognition: `POST /recognize` with multipart form field `audio` containing an audio file.

## Production

Deploy this folder to a trusted HTTPS host. Configure `AUDD_API_TOKEN` as a server-side environment secret in the hosting dashboard. Do not commit a real .env file. Configure Android to use the deployed HTTPS base URL only after deployment.

The endpoint accepts audio up to 12 MiB and forwards it to AudD. Audio is held in memory for the request and is not saved to disk by this service.
