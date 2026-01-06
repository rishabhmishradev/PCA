# PCA - Parent/Child Application

PCA is a modern Android application built using Jetpack Compose and Firebase. The app allows users to register/login and select a specific role (Parent or Child), which then personalizes their experience.

## 🚀 Features

- **Authentication**: Seamless Login and Auto-Registration using Firebase Auth.
- **Role Management**: Dedicated screen to select between 'Parent' and 'Child' roles.
- **Persistent Storage**: User roles are saved securely in Firebase Firestore.
- **Dynamic Dashboard**: Personalized greeting based on the user's saved role fetched in real-time.
- **Modern UI**: Built entirely with Material 3 and Jetpack Compose for a smooth user experience.

## 🛠️ Tech Stack

- **Language**: [Kotlin](https://kotlinlang.org/)
- **UI Framework**: [Jetpack Compose](https://developer.android.com/jetpack/compose)
- **Design System**: [Material 3](https://m3.material.io/)
- **Backend**: 
    - [Firebase Authentication](https://firebase.google.com/docs/auth) (Email/Password)
    - [Firebase Cloud Firestore](https://firebase.google.com/docs/firestore) (NoSQL Database)
- **Architecture**: State-based navigation and Reactive UI.
- **Build System**: Gradle Kotlin DSL with Version Catalog.

## 📂 Project Structure

- `MainActivity.kt`: The main entry point handling high-level navigation logic.
- `LoginScreen.kt`: Handles user authentication (Login/Sign-up).
- `RoleSelectScreen.kt`: Interface for users to choose and save their role.
- `DashboardScreen.kt`: Displays personalized content based on Firestore data.

## ⚙️ Setup Requirements

1. **Firebase Configuration**:
    - Ensure `google-services.json` is placed in the `app/` directory.
    - Enable **Email/Password** authentication in the Firebase Console.
    - Create a **Cloud Firestore** database and set appropriate rules:
      ```
      allow read, write: if request.auth != null;
      ```

2. **API Access**:
    - Ensure Cloud Firestore API is enabled in the Google Cloud Console.

---
Built with ❤️ using Android Studio and Jetpack Compose.
