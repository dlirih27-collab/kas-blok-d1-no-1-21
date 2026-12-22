// Konfigurasi Firebase yang sama persis dengan aplikasi Android Kas Blok D1 No. 1-21
// sehingga data Web dan Android tersinkron real-time dalam satu server Firestore.
export const FIREBASE_CONFIG = {
  apiKey: "AIzaSyD_aWPhSPFjJ34HZ5TD8KOg-WsjJ5dKxds",
  authDomain: "gen-lang-client-0155367179.firebaseapp.com",
  projectId: "gen-lang-client-0155367179",
  storageBucket: "gen-lang-client-0155367179.firebasestorage.app",
  messagingSenderId: "464825561503",
  // Opsional: isi Web App ID jika Anda mendaftarkan Web App tambahan di Firebase Console
  appId: ""
};

// Database Firestore bernama (sama dengan strings.xml -> firestore_database_id di Android)
export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-kasblokd-dd1c5a8a-992c-4d06-a3bf-148bf97a2be1";

export const WEB_APP_VERSION = "1.8";

// Opsional: isi "pemilik/nama-repo" GitHub Anda sebagai fallback tombol Unduh APK Android
export const DEFAULT_GITHUB_REPO = "dlirih27-collab/kas-blok-d1-no-1-21";

// Opsional: isi URL unduhan langsung file .apk (mis. Google Drive / GitHub /releases/latest/download/Kas-Blok-D1-latest.apk)
export const DEFAULT_APK_DOWNLOAD_URL = "";
