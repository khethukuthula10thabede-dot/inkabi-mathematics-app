/**
 * INKABI MATHEMATICS 23RD — Shared Firebase Web Configuration
 *
 * Connects to the EXACT SAME Firebase project, named Firestore database,
 * and deployed firestore.rules as the Android app.
 *
 * Setup before deploying (100% free on Firebase Spark plan):
 * 1. Open Firebase Console -> Project `gen-lang-client-0196461667` -> Project settings.
 * 2. Click "Add app" -> Web (</>), register "Inkabi Math 23rd PWA".
 * 3. Paste ONLY `apiKey` and `appId` from that Web app snippet below.
 * 4. In Authentication -> Settings -> Authorized domains, add your hosted HTTPS domain
 *    (e.g., `gen-lang-client-0196461667.web.app` or your GitHub Pages domain).
 */
export const FIREBASE_CONFIG = {
  apiKey: "AIzaSyDXjnGAXG2OR3LR6YjLUjsBe2dolg5NU_g",
  authDomain: "gen-lang-client-0196461667.firebaseapp.com",
  projectId: "gen-lang-client-0196461667",
  storageBucket: "gen-lang-client-0196461667.firebasestorage.app",
  messagingSenderId: "803757129273",
  appId: "1:803757129273:web:f3061daece5eab13bbd7e8"
};

export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-inkabima-95be963e-e905-4f63-88c5-5909b4609d8c";

export const BOOTSTRAP_ADMIN_EMAIL = "khethukuthula10thabede@gmail.com";
export const PLATFORM_NAME = "INKABI MATHEMATICS 23RD";
export const PLATFORM_SLOGAN = "Sinqobile Sisazonqoba Futhi!!!";
export const PLATFORM_MOTTO = "Educate • Learn • Excel";
export const MAX_FAILED_ATTEMPTS = 7;

export function isWebConfigReady() {
  return (
    Boolean(FIREBASE_CONFIG.apiKey) &&
    !FIREBASE_CONFIG.apiKey.startsWith("PASTE_") &&
    Boolean(FIREBASE_CONFIG.appId) &&
    !FIREBASE_CONFIG.appId.startsWith("PASTE_")
  );
}
