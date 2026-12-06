# VitalPulse — Tracker Adaptatif, Nutrition & Auto-Mise à Jour GitHub

Application Android native (Kotlin, Jetpack Compose, Material 3, Room SQLite, Hilt, WorkManager, OkHttp) avec mise à jour automatique déclenchée à chaque `git push` sur GitHub.

## Fonctionnalités principales

- **Mise à jour automatique sur push GitHub** :
  - Workflow GitHub Actions (`.github/workflows/auto-release.yml`) exécuté à chaque push sur `main`.
  - Compile un APK Release signé avec `versionCode` auto-incrémenté + `release-manifest.json` (SHA-256, commit, taille).
  - Supporte **dépôt GitHub privé** (via Fine-Grained Token chiffré dans Android Keystore `EncryptedSharedPreferences`, avec gestion de redirection S3/CDN GitHub sans fuite d'en-tête) **OU** **dépôt public à nom aléatoire masqué**.
  - Synchronisation à chaud du catalogue d'aliments (`catalog/foods_catalog.json`) sans même réinstaller l'APK.
- **Profil biométrique & besoins calculés intelligemment** :
  - Calcul Mifflin-St Jeor (BMR), TDEE, objectif calorique, protéines, glucides, lipides, acides gras saturés max, sucres max, fibres, sel max, hydratation recommandée (ml), calcium, fer, vitamine C, potassium.
- **Suivi nutritionnel ultra complet** :
  - Catalogue pré-rempli de produits français et de marques (Lait Lactel, Croque-Monsieur Herta / Fleury Michon / Charal / Maison, Skyr, Harrys, Barilla, Taureau Ailé, etc.).
  - Recherche en ligne **OpenFoodFacts France** par nom, marque ou code-barres EAN + création d'aliments personnalisés.
  - Calculateur temps réel par portions, grammes, ml ou cl affichant les valeurs exactes et le **% de vos besoins journaliers** avant et après ajout.
- **To-Do List adaptative & couplée** :
  - Tâches d'hydratation (`Boire 2 L d'eau`) avec incréments `+20 cl`, `+1 verre (25 cl)`, `+33 cl`, `+50 cl` synchronisés en direct avec le journal Nutrition.
  - Tâches alimentaires liées (`Boire 30 cl de lait`) avec aperçu macro/micro et ajout automatique en un clic.
  - Tâches sportives incrémentales (`Faire 20 pompes` avec `+1`, `+5`, `+10`) et masquage automatique les jours de repos.
- **Planning multi-jours, duplication & modèles** :
  - Vue semaine interactive, bascule **Jour de repos** (ex : mercredi sans pompes), duplication de tâche avec modification de cible (`20 -> 30 pompes`) et progression automatique, duplication de journée entière, modèles de journée (Blueprints) et routines récurrentes par jour de semaine.
- **Page Objectifs & Défis** :
  - Défis chiffrés (`30 pompes de suite`), suivis de régularité avec séries (`Boire 2 L d'eau tous les jours`), notes de réussite et archive des objectifs accomplis.
- **Confidentialité locale** :
  - Verrouillage PIN optionnel et export/import de sauvegarde JSON complète.

## Déploiement GitHub Privé (ou Public masqué) en 1 commande

Exécutez depuis PowerShell :

```powershell
.\scripts\setup-github-repo.ps1 -Owner "votre_user_github" -Visibility "private"
```

Le script génère un keystore Android persistant (ignoré par git dans `release_secrets/`), crée le dépôt GitHub privé (ou public au nom aléatoire `vp-core-xxxxxxxx`), configure les Secrets GitHub Actions (`ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) et pousse le code sur `main`.
