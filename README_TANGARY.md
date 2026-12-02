# TANGARY GESTION.PRO (v1.2)
**Devise :** *Observer. Organiser. Gérer. Évoluer.*

Application Android native (Kotlin, Jetpack Compose, Material 3, MVVM, Room/SQLite, WorkManager, Android Keystore, BiometricPrompt).

## 1. Identité & Continuité des Mises à Jour
- **applicationId :** `com.aistudio.tangarygestion.ktgpvw`
- **Version actuelle :** `1.2` (`versionCode = 5`)
- **Base de données Room :** Schéma `v1` conservé avec migrations non destructives obligatoires (`ALL_MIGRATIONS`) et sauvegarde de sécurité pré-migration (`DatabaseSafetyBackup` avec vérification d'intégrité par taille).
- **Signature APK :** Même certificat que v1.0, v1.1 et v1.2 builds précédents (`debug.keystore.base64`), permettant la mise à jour directe par-dessus l'application existante sans désinstallation ni perte de données.

## 2. Architecture Technique (MVVM)
- `core/activation` (`ActivationCrypto`, `ActivationPreferences`, `DeviceKeyBindingManager`, `OwnerPublicKeyConfig`, `OwnerContactConfig`) : Activation hors ligne **ECDSA P-256 (`SHA256withECDSA`)** liée à l'ID aléatoire `installId` et à la clé matérielle non exportable `AndroidKeyStore`, avec migration de transition unique (*grandfathering*) pour les installations existantes (build ≤ 4).
- `tools/tangary-license-tool/` : Outil Desktop Windows/JVM **indépendant de l'APK** réservé au propriétaire (coffre chiffré `.tkey`, génération `TNG1.`, historique, révocation, remplacement, exports CSV/JSON ; voir `tools/tangary-license-tool/README.md`).
- `core/date` (`TangaryDateUtil`) : Calendrier grégorien dynamique synchronisé sur la date réelle du téléphone, gestion exacte des années bissextiles.
- `core/currency` (`AriaryFormatter`) : Calculs monétaires strictement en entiers `Long` (Ariary malgache `MGA / Ar`).
- `core/dashboard` (`DashboardAnalytics`, `DashboardPreferences`) : Moteur BI temps réel calculé depuis Room (11 KPI Finances & Organisation, comparaison avec période précédente, isolation stricte par organisation avec consolidation explicite sur demande, personnalisation persistée via DataStore).
- `core/update` (`AppUpdateManager`, `UpdatePreferences`) : Système de mise à jour semi-automatique configurable (manifeste JSON HTTPS optionnel, vérification 24h, contrôle APK local hors ligne `packageName` + `versionCode` + signature SHA-256 + empreinte SHA-256, lancement officiel du Package Installer Android via `FileProvider`).
- `core/security` (`SecurityManager`, `SecurityPreferences`) : PIN haché PBKDF2WithHmacSHA256, biométrie `BiometricPrompt`, Android Keystore AES-256-GCM, verrouillage automatique.
- `core/notifications` (`NotificationHelper`, `ReminderWorker`) : Rappels locaux hors ligne via WorkManager (y compris rappel J-7 avant exécution des tâches).
- `core/export` (`ReportExporter`, `BackupManager`) : Rapports **PDF**, **XLSX**, **CSV**, sauvegardes chiffrées `.tangary` (AES-256-GCM) et vérification d'intégrité non destructive.
- `data/local` (`TangaryDatabase`) : 23 tables Room/SQLite (`schemas/.../1.json`).
- `data/repository` (`TangaryRepository`) : Comptabilité strictement séparée par organisation + coffre documentaire privé.

## 3. Nouveautés Dashboard BI (v1.2)
- En-tête compact avec date/heure du téléphone, centre de notifications/rappels, accès direct Paramètres, Mises à jour et Verrouillage.
- Filtres : Organisation active (isolée par défaut), bascule explicite **Consolidation globale**, sélecteur d'année, 6 périodes (**Aujourd'hui**, **Cette semaine**, **Ce mois**, **Ce trimestre**, **Cette année**, **Personnalisée**).
- 11 cartes KPI interactives avec flèches de tendance et navigation contextuelle vers les modules.
- Graphiques Canvas natifs :
  1. Courbe d'évolution financière sur 12 mois (Revenus vs Dépenses).
  2. Donut de répartition des dépenses par catégorie avec sélection tactile.
  3. Barres comparatives mensuelles (Revenus/Dépenses et Résultat net).
  4. Jauge d'exécution du budget annuel.
  5. Progression des projets actifs et productivité des tâches.
- Écran de personnalisation permettant d'afficher/masquer chaque KPI et de réordonner les sections.

## 4. Mise à jour semi-automatique & Installation sans perte de données
### Option A — Installation manuelle d'un APK local (100 % hors ligne)
1. Télécharger ou copier l'APK `1.2` sur le téléphone (sans désinstaller `1.1`).
2. Ouvrir **Modules → Mises à jour de l'application** (ou depuis **Paramètres**) et toucher **Choisir et vérifier un APK local**, ou ouvrir directement l'APK depuis le gestionnaire de fichiers.
3. L'application vérifie automatiquement l'identifiant, le `versionCode` (>= version installée) et le certificat de signature avant d'ouvrir l'installeur officiel Android.
4. Accepter **Mettre à jour** : le PIN, la base SQLite, les documents locaux et les archives `.tangary` restent intacts.

### Option B — Source en ligne configurable
1. Ouvrir **Modules → Mises à jour de l'application**.
2. Saisir l'URL HTTPS de votre manifeste JSON (`versionCode`, `versionName`, `releaseNotes`, `apkUrl`, `fileSizeBytes`, `sha256Checksum`, `expectedPackageName`).
3. Sans URL configurée, aucune connexion réseau n'est tentée et la vérification manuelle locale reste disponible.

## 5. Sauvegarde et vérification d'intégrité (`.tangary`)
1. Ouvrir **Modules → Paramètres, Sécurité & Sauvegardes**.
2. Créer une **Sauvegarde locale** ou **Exporter (.tangary)** (chiffrée AES-256-GCM).
3. Utiliser **Vérifier** (sur une archive locale) ou **Vérifier l'intégrité d'un fichier .tangary** pour valider le mot de passe et le schéma sans modifier les données actuelles.

## 6. Développeur
- **Application :** TANGARY GESTION.PRO
- **Développeur :** HERILANTO TIANA RAKOTONDRAY
- **Email :** rakotondrazayherilanto@gmail.com
- **Facebook :** Herilanto Tiana Rakotondrazay
- **Téléphone / WhatsApp :** 0341922397 (+261341922397)
