// Uploads sample-wallpapers.json into the `wallpapers` collection.
// Usage:
//   export GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json
//   npm install && npm run seed
import { readFileSync } from "node:fs";
import { initializeApp, applicationDefault } from "firebase-admin/app";
import { getFirestore, Timestamp } from "firebase-admin/firestore";

initializeApp({ credential: applicationDefault() });
const db = getFirestore();

const items = JSON.parse(readFileSync(new URL("./sample-wallpapers.json", import.meta.url), "utf8"));
const batch = db.batch();
const now = Date.now();

items.forEach((item, index) => {
  const { id, ...data } = item;
  batch.set(db.collection("wallpapers").doc(id), {
    ...data,
    createdAt: Timestamp.fromMillis(now - index * 60_000), // newest first, in file order
  });
});

await batch.commit();
console.log(`Seeded ${items.length} wallpapers. The app updates instantly — no restart needed.`);
