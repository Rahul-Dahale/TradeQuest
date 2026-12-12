# TradeQuest: Firebase setup

## Firebase (free Spark plan)
1. Firebase console > Add project. Build > Authentication > Sign-in method > **Email/Password: Enable**.
2. Build > Firestore Database > Create database. Rules tab > paste `firestore.rules` > **Publish**.
   Publish the rules again after every update. QR transfers, referral bonuses and account deletion need the latest rules.
3. Project settings > Your apps > Android > package name `com.tradequest` > download **google-services.json** into `app/`.
4. Authentication > Templates > Password reset: edit the sender name and wording if you like.

## Owner tools
See `admin/ADMIN_GUIDE.md` to change coins or passwords for any user (only you can do this).

## Build and share
Open this folder in Android Studio (Gradle JDK 17 or 21), sync, Run. Build > Build APK(s) to share.
