# TANGARY OWNER LICENSE TOOL — Guide Complet Windows (Hors Ligne)

**Dossier :** `tools/tangary-license-tool/`  
Cet outil Desktop JVM est **totalement indépendant de l'application Android (`:app`)**. Il n'est jamais compilé ni inclus dans l'APK distribué.

---

## 1. Prérequis sur Windows
1. **Java JDK 11 ou supérieur** (recommandé : **JDK 17** ou **JDK 21**, par exemple Eclipse Temurin ou le JDK d'Android Studio).
2. **Gradle** (version 8.x / 9.x) disponible dans le `PATH` Windows.

Vérification dans **PowerShell** ou **CMD** :
```powershell
java -version
gradle -v
```

---

## 2. Ouverture et exécution de l'outil sous Windows

### Méthode A — Via PowerShell / CMD
Depuis le dossier racine décompressé du projet :
```powershell
cd tools\tangary-license-tool
gradle run
```

### Méthode B — Via le lanceur Windows fourni
Double-cliquez sur `launch-windows.bat` dans `tools\tangary-license-tool\` ou exécutez :
```powershell
tools\tangary-license-tool\launch-windows.bat
```

### Vérification par tests unitaires (optionnel)
```powershell
cd tools\tangary-license-tool
gradle test
```

---

## 3. Création du premier coffre propriétaire `.tkey` (À FAIRE UNE SEULE FOIS)

> **RÈGLE CRITIQUE :** Ne générez **pas** une nouvelle paire de clés à chaque utilisation. Une seule paire ECDSA P-256 doit être conservée durablement pour toutes vos futures licences TANGARY GESTION.PRO.

1. Lancez l'outil et ouvrez l'onglet **`1. Coffre Clé Privée`**.
2. Cliquez **une seule fois** sur **`Générer nouvelle paire ECDSA P-256`**.
3. Définissez une **phrase secrète robuste** (minimum 8 caractères ; recommandé : 14+ caractères).
4. L'outil chiffre la clé privée PKCS#8 en **PBKDF2WithHmacSHA256 (120 000 itérations) + AES-256-GCM** et la stocke hors du dossier projet dans :
   `%USERPROFILE%\.tangary-owner-vault\owner-key.tkey`
5. Lors de toutes vos ouvertures suivantes, cliquez **uniquement** sur **`Déverrouiller coffre (.tkey)`**.

---

## 4. Extraction de la clé publique SPKI Base64 et intégration Android

1. Dans l'onglet **`1. Coffre Clé Privée`** (coffre déverrouillé), notez l'**`Empreinte clé publique (SHA-256)`**.
2. Cliquez sur **`Copier la clé publique pour l'app Android`**.
3. Ouvrez dans le projet Android :
   `app\src\main\java\com\example\core\activation\OwnerPublicKeyConfig.kt`
4. Remplacez la valeur de `OWNER_PUBLIC_KEY_SPKI_BASE64` par la clé publique copiée (`"MFkw..."`).
5. Recompilez l'APK en conservant `debug.keystore.base64` (`SHA-256 = 9E:5F:7E:58:58:D4:75:BF:D5:F7:91:FB:FB:7D:9F:7D:4D:11:D1:10:D3:3C:43:CF:D6:AA:26:2C:BA:F3:10:64`), `applicationId = "com.aistudio.tangarygestion.ktgpvw"`, `versionName = "1.2"` et `versionCode = 5`.
   - Pour reconstruire `debug.keystore` sous Windows depuis `debug.keystore.base64` :
     ```powershell
     [IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content debug.keystore.base64 -Raw)))
     gradle :app:assembleDebug
     ```

---

## 5. Génération de licences permanentes (`TNG1.`), historique, révocation et exports
1. Onglet **`2. Générer une Licence`** : collez le message WhatsApp/SMS reçu de l'utilisateur et cliquez sur **`Extraire ID et Empreinte automatiquement`** (ou saisissez manuellement `installId` et `deviceFp`), puis cliquez sur **`Générer licence permanente signée`**.
2. La licence produite (`TNG1.<payload>.<signature>`) est signée en **ECDSA P-256 (`SHA256withECDSA`)** pour `com.aistudio.tangarygestion.ktgpvw` (type `PERMANENT`, statut `ACTIVE`, liée simultanément à `installId` et à l'empreinte de clé `AndroidKeyStore` du téléphone).
3. Onglet **`3. Historique, Révocation & Export`** : consultez l'historique (`%USERPROFILE%\.tangary-owner-vault\licenses-registry.json`), révoquez (`REVOKED`), remplacez (`REPLACED` vers un nouveau téléphone) ou exportez en **CSV** et **JSON**.

---

## 6. Sauvegarde et restauration du coffre propriétaire `.tkey`
- **Sauvegarder :** Onglet 1 → **`Sauvegarder clé privée (.tkey)`** → enregistrez sur support externe chiffré hors ligne (clé USB / coffre personnel). Ne placez jamais de fichier `.tkey` dans le dossier `app/` ni dans une archive distribuée.
- **Restaurer sur un autre PC :** Onglet 1 → **`Restaurer depuis sauvegarde (.tkey)`** → sélectionnez votre fichier `.tkey`, saisissez votre phrase secrète et vérifiez que l'**`Empreinte clé publique (SHA-256)`** est identique.
