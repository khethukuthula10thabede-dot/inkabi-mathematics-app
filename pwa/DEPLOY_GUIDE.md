# INKABI MATHEMATICS 23RD — Samsung Phone-Only Free Deployment Guide

You do **not** need a computer, laptop, terminal, paid subscription, credit card, or Google Play Console. Everything below works straight from **Chrome or Samsung Internet** on your Samsung Android phone!

Your existing Android app, Firebase Authentication, Cloud Firestore database (`ai-studio-android-inkabima-95be963e-e905-4f63-88c5-5909b4609d8c`), and security rules are already live and shared automatically.

---

## Easiest Phone-Only Method (100% Free): AI Studio → GitHub → GitHub Pages

### Step 1: Push this project to GitHub (From Your Phone)
1. Tap the **GitHub** button in AI Studio (or open the menu in the top corner → GitHub).
2. Sign in to your free GitHub account (create one free at `https://github.com` if you don't have one).
3. Create/select a **public** repository (public GitHub Pages hosting is free forever with HTTPS included — no credit card!).
4. Push the project.

### Step 2: Get Your Free Firebase Web Keys (2 Minutes)
1. On your phone browser, open `https://console.firebase.google.com/` and sign in with `khethukuthula10thabede@gmail.com`.
2. Tap project **`gen-lang-client-0196461667`**.
3. Tap **Project settings** (gear icon) → scroll to **Your apps** → tap **Add app** → choose **Web (`</>`)**.
4. Enter name `Inkabi Math 23rd PWA` and tap **Register app** (skip Hosting/billing).
5. Copy the **`apiKey`** and **`appId`** values shown on screen.

### Step 3: Paste Those 2 Values Inside GitHub on Your Phone
1. Open your repository on `https://github.com` in Chrome or Samsung Internet.
2. Tap **`pwa`** → **`firebase-config.js`** → tap the **pencil (Edit)** icon.
3. Replace:
   - `PASTE_FIREBASE_WEB_APP_API_KEY` with your copied `apiKey`
   - `PASTE_FIREBASE_WEB_APP_ID` with your copied `appId`
4. Tap **Commit changes** (green button) → **Commit changes**.

### Step 4: Turn On Free HTTPS Hosting (GitHub Pages)
1. Inside your GitHub repository, tap **Settings** → **Pages**.
   *(Tip: If you don't see Settings tabs clearly on mobile, tap the **⋮** menu in Chrome/Samsung Internet → turn on **Desktop site** for 1 minute.)*
2. Under **Build and deployment** → **Source**, select **GitHub Actions**.
3. Wait about 1 minute. Your **Deploy INKABI MATHEMATICS 23RD PWA** workflow (`.github/workflows/deploy-pwa.yml`) runs automatically in the cloud!
4. Refresh **Settings → Pages** to see your free HTTPS link:
   - `https://<your-github-username>.github.io/<your-repo-name>/`

### Step 5: Allow Google Sign-In on Your New Link
1. Go back to `https://console.firebase.google.com/` → project **`gen-lang-client-0196461667`**.
2. Tap **Authentication** → **Settings** → **Authorized domains** → **Add domain**.
3. Paste `<your-github-username>.github.io` (without `https://` or the repo name) and tap **Add**.

### Step 6: Install on Samsung Android Phones
1. Open your live link (`https://<your-github-username>.github.io/<your-repo-name>/`) in **Chrome** or **Samsung Internet**.
2. Tap the gold **Install** banner at the top (or **Menu ≡ / ⋮ → Add page to → Home screen / Install app**).
3. Share that same HTTPS link on WhatsApp so teachers, students, and Class Reps can install **INKABI MATHEMATICS 23RD** on their phones in one tap!

---

## Alternative Phone-Only Method: Netlify Drop (No GitHub Needed)
*(If you prefer uploading directly without GitHub)*
1. On your phone browser, open `https://app.netlify.com/drop` and sign in with a free account (no card required).
2. Download this project ZIP from AI Studio, open **My Files** on your Samsung phone, extract it, edit `pwa/firebase-config.js` with a free text editor (or paste your keys on GitHub), and zip the **contents** of the `pwa/` folder (so `index.html` is at the top level of the ZIP).
3. Select that ZIP on `app.netlify.com/drop`. Netlify gives you an instant `https://something.netlify.app` link.
4. Add `something.netlify.app` to Firebase Console → **Authentication → Authorized domains**.

---

## Free-Tier Notes
- **All links inside `pwa/` are relative (`./`)**, so the PWA and offline mode work on GitHub Pages subfolder links, Netlify, Cloudflare Pages, and Firebase Hosting.
- **No computer needed for future updates**: whenever you push from AI Studio or edit a file in `pwa/` on GitHub's mobile website, GitHub automatically updates your live app in ~1 minute.
- **No paid services**: Google Sign-In, Firestore (Spark free tier), free Jitsi live rooms (`https://meet.jit.si/...`), and `https://` study material links require zero billing.
- **Direct APK option**: You can also share the native Android APK directly without Google Play Console if you prefer installing the native app alongside the PWA.
