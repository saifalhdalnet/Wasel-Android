const { onCall, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");
admin.initializeApp();

exports.searchUserByEmail = onCall(async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "يجب تسجيل الدخول أولاً.");
  const email = String(request.data?.email || "").trim().toLowerCase();
  if (!email || !email.includes("@")) throw new HttpsError("invalid-argument", "البريد الإلكتروني غير صحيح.");

  // لا نعيد إلا الحقول الضرورية، ولا نكشف قائمة المستخدمين كاملة للتطبيق.
  const snapshot = await admin.firestore().collection("users")
    .where("email", "==", email).limit(1).get();
  if (snapshot.empty) return { found: false };
  const doc = snapshot.docs[0];
  const profile = doc.data();
  return {
    found: true,
    uid: doc.id,
    email: profile.email || email,
    displayName: profile.displayName || email.split("@")[0]
  };
});
