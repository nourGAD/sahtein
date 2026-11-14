# Sahtein v0.2: AI setup (step by step)

What you're setting up:

```
Phone app ──HTTPS──▶ Cloud Run "sahtein-ai" (holds the Gemini key, counts limits in Firestore) ──▶ Gemini API
```

- **Whole-app daily limit** = `DAILY_GLOBAL_LIMIT` (default 300 AI calls/day). If Google's own quota or billing cap runs out first, the server detects it and treats the day as used up.
- **Per user** = `PER_USER_LIMIT` = **8 per day**, always inside the whole-app limit.
- When either limit runs out, users see **"The AI is resting 😴 Come back tomorrow"** and the app switches them to normal logging (search / voice / recent).
- Limits reset at **midnight Cairo time**.
- Follow-up questions (oil? portion?) do **not** use up one of the user's 8.

Everything below runs in **Google Cloud Shell** (browser terminal, nothing to install).

---

## 1. Google Cloud project + billing (5 min)
1. Go to <https://console.cloud.google.com> → project picker → **New project** → name it `sahtein` → Create.
2. Copy the **Project ID** shown (e.g. `sahtein-472815`).
3. **Billing** → link a billing account to this project.

## 2. Gemini API key on the paid tier (5 min)
1. Go to <https://aistudio.google.com/apikey> → **Create API key** → choose the `sahtein` project → copy the key.
2. In AI Studio set up billing for that project (paid tier). On the paid tier Google does **not** use your users' photos to improve its products, which the privacy policy promises.
3. In AI Studio check the exact name of the model you want (default here is `gemini-flash-latest`).

## 3. Open Cloud Shell and run these (10 min)
Click the `>_` icon (top right of the Cloud console). Replace `YOUR_PROJECT_ID` and `PASTE_GEMINI_KEY`.

```bash
gcloud config set project YOUR_PROJECT_ID
PROJECT_ID=$(gcloud config get-value project)
PROJECT_NUMBER=$(gcloud projects describe $PROJECT_ID --format='value(projectNumber)')
SA=${PROJECT_NUMBER}-compute@developer.gserviceaccount.com

# APIs
gcloud services enable run.googleapis.com cloudbuild.googleapis.com artifactregistry.googleapis.com \
  firestore.googleapis.com secretmanager.googleapis.com

# Database for the daily counters
gcloud firestore databases create --location=europe-west1

# Secrets (the Gemini key never goes into the app or GitHub)
printf "%s" "PASTE_GEMINI_KEY" | gcloud secrets create gemini-key --data-file=-
openssl rand -base64 32 | tr -d '\n' | gcloud secrets create session-secret --data-file=-

# Permissions for the service that runs/builds the server
for ROLE in roles/secretmanager.secretAccessor roles/datastore.user roles/run.builder roles/logging.logWriter; do
  gcloud projects add-iam-policy-binding $PROJECT_ID --member=serviceAccount:$SA --role=$ROLE --condition=None
done

# Auto-delete old counters after ~2 days
gcloud firestore fields ttls update expireAt --collection-group=ai_users --enable-ttl --async
gcloud firestore fields ttls update expireAt --collection-group=ai_sessions --enable-ttl --async
```

## 4. Deploy the server (5 min)
Get the code into Cloud Shell (pick one):
- `git clone https://github.com/<you>/<repo>.git && cd <repo>/server`, or
- Cloud Shell ⋮ menu → **Upload** → upload the `server` folder, then `cd server`.

```bash
gcloud run deploy sahtein-ai --source . --region europe-west1 --allow-unauthenticated \
  --max-instances 3 --memory 512Mi --timeout 90 \
  --set-secrets GEMINI_API_KEY=gemini-key:latest,SESSION_SECRET=session-secret:latest \
  --set-env-vars DAILY_GLOBAL_LIMIT=300,PER_USER_LIMIT=8,TZ_NAME=Africa/Cairo,GEMINI_MODEL=gemini-flash-latest
```
If it asks to create an Artifact Registry repository, answer **Y**.
At the end it prints **Service URL** like `https://sahtein-ai-xxxxx-ew.a.run.app`. Copy it.

### Test it
```bash
URL=https://sahtein-ai-xxxxx-ew.a.run.app        # your Service URL
ID=123e4567-e89b-12d3-a456-426614174000
curl $URL/healthz
curl -H "x-install-id: $ID" $URL/v1/quota
curl -X POST -H "x-install-id: $ID" -H "content-type: application/json" \
  -d '{"mode":"text","text":"طبق كشري كبير وكانز بيبسي","meal":"Lunch"}' $URL/v1/analyze
```
The last call should return items with calories. If you see `ai_failed`, run
`gcloud run services logs read sahtein-ai --region europe-west1 --limit 30` and send me the output.

## 5. Protect your wallet (2 min)
Billing → **Budgets & alerts** → Create budget → e.g. **$10/month**, alerts at 50%, 90%, 100% → your email.
Change limits any time (no app update needed):
```bash
gcloud run services update sahtein-ai --region europe-west1 --update-env-vars DAILY_GLOBAL_LIMIT=500,PER_USER_LIMIT=8
```
After a few days, check Billing → Reports to see the real cost per day and adjust `DAILY_GLOBAL_LIMIT`.

## 6. Connect the app (2 min)
1. Copy the new project files over your repo (keep your `keystore.properties` and `sahtein-upload.jks`; they're git-ignored).
2. In the project's **`gradle.properties`** add your Service URL:
   ```
   AI_BASE_URL=https://sahtein-ai-xxxxx-ew.a.run.app
   ```
3. Build: `./gradlew clean bundleRelease` (version code is already 2).
4. Upload `app/build/outputs/bundle/release/app-release.aab` to the testing track, plus `app/build/outputs/mapping/release/mapping.txt` as the deobfuscation file.

Without `AI_BASE_URL` the app still builds; the AI tab just shows the "resting" card.

## 7. Play Console updates (10 min)
- **Privacy policy:** replace the hosted `privacy.html` with the new one (v0.2). It now covers AI, the random install ID and barcode lookups.
- **Data safety** → edit:
  - Data collected: **Photos** (Photos and videos), **Other user-generated content** (meal descriptions), **Device or other IDs** (random install ID).
  - For each: *Collected* ✓, *Shared* ✗ (Google Cloud/Gemini act as our service provider), *Processed ephemerally* ✓ for photos and descriptions, *Required*: ✗ optional, Purpose: **App functionality**.
  - Encrypted in transit: **Yes**.
- **App content → Health apps**: unchanged.

## 8. Test checklist on your phone
- AI tab → 📸 photo of a meal → it may ask 1–3 questions → result with grams you can adjust → **Add all**.
- Type or say "رغيفين فول وبيضة" → Analyse with AI.
- "Come back tomorrow" test: temporarily set `PER_USER_LIMIT=1`, use AI twice → the second time shows the resting card and **Log normally** opens search. Set it back to 8.
- Search tab → barcode button → scan a packaged product.
- Long-press home screen → Widgets → Sahtein → add the widget.
