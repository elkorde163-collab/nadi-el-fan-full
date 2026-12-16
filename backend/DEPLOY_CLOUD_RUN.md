# NADI EL FAN backend — Google Cloud Run

The Android app uses Firebase's default Firestore database. Deploy in Google Cloud project
`nadi-el-fan-5c3f7` and attach a runtime service account with Firestore access.
Never upload a Firebase service-account JSON file into this repository.

## One-time setup

1. Enable Cloud Run, Cloud Build, Artifact Registry, Secret Manager, Firebase Authentication,
   and Cloud Firestore APIs for project `nadi-el-fan-5c3f7`.
2. Create a dedicated runtime service account named `nadi-backend-runtime`.
3. Grant it `roles/datastore.user` on the project.
4. In Secret Manager, create a secret named `agora-app-certificate` and store the
   Primary App Certificate from the new Agora project.
5. Grant the runtime service account `roles/secretmanager.secretAccessor` on that secret.

## Deploy

From the repository root, with Google Cloud CLI authenticated and the required APIs enabled:

```bash
gcloud config set project nadi-el-fan-5c3f7
gcloud run deploy nadi-el-fan-backend --source backend --region us-central1 --allow-unauthenticated --service-account nadi-backend-runtime@nadi-el-fan-5c3f7.iam.gserviceaccount.com --set-env-vars GOOGLE_CLOUD_PROJECT=nadi-el-fan-5c3f7,AGORA_APP_ID=faad110db1b24510ad271001d6c4c329 --set-secrets AGORA_APP_CERTIFICATE=agora-app-certificate:latest
```

The service is public for Android network access, but the token endpoint requires a valid
Firebase ID token and verifies that the user is a participant in the room. Publishing rights
come from the participant's Firestore role, not a client query parameter.

After deployment, test `https://SERVICE_URL/health`. Set the resulting base URL as
`AGORA_TOKEN_SERVER_URL` in the Android project's root `.env` (without an API path),
then build a new signed APK.

Do not set `FIRESTORE_DATABASE_ID`; the backend now uses the default Firestore database.
