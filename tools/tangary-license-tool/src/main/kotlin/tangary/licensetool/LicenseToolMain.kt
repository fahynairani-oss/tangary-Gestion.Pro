package tangary.licensetool

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JFileChooser
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JPasswordField
import javax.swing.JScrollPane
import javax.swing.JTabbedPane
import javax.swing.JTable
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.ListSelectionModel
import javax.swing.SwingUtilities
import javax.swing.WindowConstants
import javax.swing.table.DefaultTableModel

fun main(args: Array<String>) {
    if (args.contains("--cli")) {
        runCli(args)
        return
    }
    SwingUtilities.invokeLater {
        TangaryLicenseDesktopFrame().isVisible = true
    }
}

private fun defaultVaultDir(): File {
    val home = System.getProperty("user.home") ?: "."
    return File(home, ".tangary-owner-vault").apply { mkdirs() }
}

private fun runCli(args: Array<String>) {
    val vaultDir = defaultVaultDir()
    val vaultFile = File(vaultDir, "owner-key.tkey")
    val registry = LicenseRegistryStore(File(vaultDir, "licenses-registry.json"))
    println("=== TANGARY GESTION.PRO — Outil Propriétaire Hors Ligne (CLI) ===")
    println("Coffre : ${vaultFile.absolutePath}")
    println("Commandes : --init-vault | --issue <installId> <deviceFp> | --export-csv <file> | --export-json <file>")
    when {
        args.contains("--export-csv") -> {
            val out = File(args.getOrNull(args.indexOf("--export-csv") + 1) ?: "tangary_licenses.csv")
            registry.exportToCsv(out)
            println("Export CSV effectué : ${out.absolutePath}")
        }
        args.contains("--export-json") -> {
            val out = File(args.getOrNull(args.indexOf("--export-json") + 1) ?: "tangary_licenses.json")
            registry.exportToJson(out)
            println("Export JSON effectué : ${out.absolutePath}")
        }
        else -> println("Lancez sans --cli pour l'interface graphique Desktop.")
    }
}

class TangaryLicenseDesktopFrame : JFrame("TANGARY GESTION.PRO — Générateur de Licences Propriétaire") {
    private val vaultDir = defaultVaultDir()
    private val defaultVaultFile = File(vaultDir, "owner-key.tkey")
    private val registryStore = LicenseRegistryStore(File(vaultDir, "licenses-registry.json"))

    private var loadedVault: LoadedOwnerVault? = null
    private var replacingLicenseId: String? = null

    private val vaultStatusLabel = JLabel("Coffre propriétaire verrouillé (${defaultVaultFile.absolutePath})")
    private val publicKeyArea = JTextArea(4, 56).apply {
        isEditable = false
        lineWrap = true
        font = Font(Font.MONOSPACED, Font.PLAIN, 12)
    }
    private val publicKeyShaLabel = JLabel("Empreinte clé publique : —")

    private val requestPasteArea = JTextArea(4, 50).apply {
        lineWrap = true
        font = Font(Font.MONOSPACED, Font.PLAIN, 12)
    }
    private val installIdField = JTextField(28).apply { font = Font(Font.MONOSPACED, Font.BOLD, 13) }
    private val deviceFpField = JTextField(46).apply { font = Font(Font.MONOSPACED, Font.PLAIN, 12) }
    private val clientLabelField = JTextField(32)
    private val replaceBannerLabel = JLabel("Mode : Nouvelle activation permanente").apply {
        foreground = Color(0x0F, 0x8B, 0x6D)
    }
    private val generatedKeyArea = JTextArea(5, 56).apply {
        isEditable = false
        lineWrap = true
        font = Font(Font.MONOSPACED, Font.BOLD, 12)
    }

    private val tableModel = object : DefaultTableModel(
        arrayOf("ID Licence", "ID Installation", "Empreinte Tél.", "Client", "Statut", "Date émission", "Remplace / Motif"),
        0
    ) {
        override fun isCellEditable(row: Int, column: Int): Boolean = false
    }
    private val historyTable = JTable(tableModel).apply {
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        rowHeight = 24
    }
    private var currentRecords: List<IssuedLicenseRecord> = emptyList()

    init {
        defaultCloseOperation = WindowConstants.EXIT_ON_CLOSE
        minimumSize = Dimension(900, 680)
        setLocationRelativeTo(null)

        val tabs = JTabbedPane()
        tabs.addTab("1. Coffre Clé Privée", buildVaultPanel())
        tabs.addTab("2. Générer une Licence", buildGeneratorPanel())
        tabs.addTab("3. Historique, Révocation & Export", buildHistoryPanel())

        contentPane.layout = BorderLayout()
        contentPane.add(tabs, BorderLayout.CENTER)
        refreshHistoryTable()
        refreshVaultUiState()
    }

    private fun buildVaultPanel(): JPanel {
        val panel = JPanel(GridBagLayout())
        panel.border = BorderFactory.createEmptyBorder(16, 16, 16, 16)
        val c = GridBagConstraints().apply {
            insets = Insets(6, 6, 6, 6)
            fill = GridBagConstraints.HORIZONTAL
            anchor = GridBagConstraints.WEST
            weightx = 1.0
        }

        c.gridy = 0
        panel.add(vaultStatusLabel, c)

        c.gridy = 1
        panel.add(publicKeyShaLabel, c)

        c.gridy = 2
        val btnRow = JPanel(FlowLayout(FlowLayout.LEFT, 8, 4))
        val btnGenerate = JButton("Générer nouvelle paire ECDSA P-256").apply {
            addActionListener { onGenerateNewVault() }
        }
        val btnUnlock = JButton("Déverrouiller coffre (.tkey)").apply {
            addActionListener { onUnlockVault() }
        }
        val btnBackup = JButton("Sauvegarder clé privée (.tkey)").apply {
            addActionListener { onBackupVault() }
        }
        val btnRestore = JButton("Restaurer depuis sauvegarde (.tkey)").apply {
            addActionListener { onRestoreVault() }
        }
        btnRow.add(btnGenerate)
        btnRow.add(btnUnlock)
        btnRow.add(btnBackup)
        btnRow.add(btnRestore)
        panel.add(btnRow, c)

        c.gridy = 3
        panel.add(JLabel("Clé publique propriétaire (à placer uniquement dans OwnerPublicKeyConfig.kt) :"), c)

        c.gridy = 4
        c.weighty = 1.0
        c.fill = GridBagConstraints.BOTH
        panel.add(JScrollPane(publicKeyArea), c)

        c.gridy = 5
        c.weighty = 0.0
        c.fill = GridBagConstraints.NONE
        val copyPubBtn = JButton("Copier la clé publique pour l'app Android").apply {
            addActionListener {
                val txt = publicKeyArea.text.trim()
                if (txt.isNotBlank()) {
                    copyText(txt)
                    showInfo("Clé publique copiée dans le presse-papiers.")
                }
            }
        }
        panel.add(copyPubBtn, c)
        return panel
    }

    private fun buildGeneratorPanel(): JPanel {
        val panel = JPanel(GridBagLayout())
        panel.border = BorderFactory.createEmptyBorder(16, 16, 16, 16)
        val c = GridBagConstraints().apply {
            insets = Insets(6, 6, 6, 6)
            fill = GridBagConstraints.HORIZONTAL
            anchor = GridBagConstraints.WEST
            weightx = 1.0
        }

        c.gridy = 0
        panel.add(replaceBannerLabel, c)

        c.gridy = 1
        panel.add(JLabel("Coller le message complet reçu par WhatsApp / SMS (auto-remplissage) :"), c)

        c.gridy = 2
        panel.add(JScrollPane(requestPasteArea), c)

        c.gridy = 3
        val parseRow = JPanel(FlowLayout(FlowLayout.LEFT, 8, 2))
        parseRow.add(JButton("Extraire ID et Empreinte automatiquement").apply {
            addActionListener {
                val parsed = OwnerVaultCrypto.parseActivationRequestText(requestPasteArea.text)
                if (parsed != null) {
                    installIdField.text = parsed.installId
                    deviceFpField.text = parsed.deviceFingerprint
                } else {
                    showError("Impossible de détecter l'ID TNG-... et l'empreinte dans le texte collé.")
                }
            }
        })
        parseRow.add(JButton("Annuler mode remplacement").apply {
            addActionListener {
                replacingLicenseId = null
                replaceBannerLabel.text = "Mode : Nouvelle activation permanente"
            }
        })
        panel.add(parseRow, c)

        c.gridy = 4
        panel.add(JLabel("Identifiant d'installation (installId) :"), c)
        c.gridy = 5
        panel.add(installIdField, c)

        c.gridy = 6
        panel.add(JLabel("Empreinte clé publique téléphone (deviceFp) :"), c)
        c.gridy = 7
        panel.add(deviceFpField, c)

        c.gridy = 8
        panel.add(JLabel("Nom / Libellé utilisateur (optionnel) :"), c)
        c.gridy = 9
        panel.add(clientLabelField, c)

        c.gridy = 10
        val genRow = JPanel(FlowLayout(FlowLayout.LEFT, 8, 4))
        genRow.add(JButton("Générer licence permanente signée").apply {
            addActionListener { onIssueLicense() }
        })
        genRow.add(JButton("Copier la clé générée").apply {
            addActionListener {
                val k = generatedKeyArea.text.trim()
                if (k.isNotBlank()) {
                    copyText(k)
                    showInfo("Clé d'activation copiée.")
                }
            }
        })
        panel.add(genRow, c)

        c.gridy = 11
        c.weighty = 1.0
        c.fill = GridBagConstraints.BOTH
        panel.add(JScrollPane(generatedKeyArea), c)
        return panel
    }

    private fun buildHistoryPanel(): JPanel {
        val panel = JPanel(BorderLayout(8, 8))
        panel.border = BorderFactory.createEmptyBorder(14, 14, 14, 14)

        panel.add(JScrollPane(historyTable), BorderLayout.CENTER)

        val actions = JPanel(FlowLayout(FlowLayout.LEFT, 8, 6))
        actions.add(JButton("Copier la clé sélectionnée").apply {
            addActionListener {
                selectedRecord()?.let {
                    copyText(it.licenseKey)
                    showInfo("Clé ${it.licenseId} copiée.")
                }
            }
        })
        actions.add(JButton("Révoquer la licence").apply {
            addActionListener { onRevokeSelected() }
        })
        actions.add(JButton("Remplacer (nouveau téléphone)").apply {
            addActionListener { onReplaceSelected() }
        })
        actions.add(JButton("Exporter CSV").apply {
            addActionListener { onExportFile(isCsv = true) }
        })
        actions.add(JButton("Exporter JSON").apply {
            addActionListener { onExportFile(isCsv = false) }
        })
        panel.add(actions, BorderLayout.SOUTH)
        return panel
    }

    private fun onGenerateNewVault() {
        if (defaultVaultFile.exists()) {
            val confirm = JOptionPane.showConfirmDialog(
                this,
                "Un coffre existe déjà (${defaultVaultFile.name}). Écraser l'ancienne clé privée ?",
                "Confirmation critique",
                JOptionPane.YES_NO_OPTION
            )
            if (confirm != JOptionPane.YES_OPTION) return
        }
        val pass = promptPassphrase("Définir la phrase secrète (min. 8 caractères) :") ?: return
        runCatching {
            val kp = OwnerVaultCrypto.generateOwnerKeyPair()
            loadedVault = OwnerVaultCrypto.saveEncryptedVault(defaultVaultFile, kp, pass)
            refreshVaultUiState()
            showInfo("Paire ECDSA P-256 générée et chiffrée dans ${defaultVaultFile.absolutePath}")
        }.onFailure { showError(it.message ?: "Erreur génération coffre.") }
    }

    private fun onUnlockVault() {
        if (!defaultVaultFile.exists()) {
            showError("Aucun coffre trouvé. Générez d'abord une paire de clés ou restaurez une sauvegarde .tkey.")
            return
        }
        val pass = promptPassphrase("Phrase secrète du coffre :") ?: return
        runCatching {
            loadedVault = OwnerVaultCrypto.loadEncryptedVault(defaultVaultFile, pass)
            refreshVaultUiState()
            showInfo("Coffre propriétaire déverrouillé.")
        }.onFailure { showError("Phrase secrète incorrecte ou coffre corrompu.") }
    }

    private fun onBackupVault() {
        val vault = loadedVault ?: run {
            showError("Déverrouillez d'abord le coffre propriétaire.")
            return
        }
        val chooser = JFileChooser(vaultDir).apply {
            selectedFile = File("tangary-owner-backup-${System.currentTimeMillis()}.tkey")
        }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return
        val pass = promptPassphrase("Phrase secrète pour protéger la sauvegarde .tkey :") ?: return
        runCatching {
            OwnerVaultCrypto.exportVaultBackup(vault, chooser.selectedFile, pass)
            showInfo("Sauvegarde chiffrée créée : ${chooser.selectedFile.absolutePath}")
        }.onFailure { showError(it.message ?: "Échec sauvegarde.") }
    }

    private fun onRestoreVault() {
        val chooser = JFileChooser(vaultDir)
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
        val pass = promptPassphrase("Phrase secrète de cette sauvegarde .tkey :") ?: return
        runCatching {
            val restored = OwnerVaultCrypto.loadEncryptedVault(chooser.selectedFile, pass)
            OwnerVaultCrypto.exportVaultBackup(restored, defaultVaultFile, pass)
            loadedVault = restored
            refreshVaultUiState()
            showInfo("Clé privée restaurée. Empreinte publique : ${restored.publicKeySha256}")
        }.onFailure { showError("Impossible de restaurer : mot de passe incorrect ou fichier invalide.") }
    }

    private fun onIssueLicense() {
        val vault = loadedVault ?: run {
            showError("Déverrouillez d'abord votre coffre propriétaire (onglet 1).")
            return
        }
        runCatching {
            val (key, payload) = OwnerVaultCrypto.signPermanentLicense(
                privateKey = vault.privateKey,
                installId = installIdField.text,
                deviceFingerprint = deviceFpField.text
            )
            val entry = registryStore.recordNewLicense(
                payload = payload,
                licenseKey = key,
                clientLabel = clientLabelField.text,
                replacesLicenseId = replacingLicenseId
            )
            generatedKeyArea.text = key
            replacingLicenseId = null
            replaceBannerLabel.text = "Mode : Nouvelle activation permanente (${entry.licenseId} enregistrée)"
            refreshHistoryTable()
            copyText(key)
            showInfo("Licence ${entry.licenseId} générée, enregistrée et copiée dans le presse-papiers.")
        }.onFailure { showError(it.message ?: "Impossible de générer la licence.") }
    }

    private fun onRevokeSelected() {
        val rec = selectedRecord() ?: return
        val reason = JOptionPane.showInputDialog(this, "Motif obligatoire de révocation pour ${rec.licenseId} :")
            ?: return
        runCatching {
            registryStore.revokeLicense(rec.licenseId, reason)
            refreshHistoryTable()
            showInfo("Licence ${rec.licenseId} marquée REVOKED.")
        }.onFailure { showError(it.message ?: "Erreur révocation.") }
    }

    private fun onReplaceSelected() {
        val rec = selectedRecord() ?: return
        replacingLicenseId = rec.licenseId
        clientLabelField.text = rec.clientLabel
        installIdField.text = ""
        deviceFpField.text = ""
        generatedKeyArea.text = ""
        replaceBannerLabel.text = "Mode REMPLACEMENT de ${rec.licenseId} (${rec.installId}) — saisissez le nouvel ID et la nouvelle empreinte"
        showInfo("Saisissez le nouvel ID et l'empreinte du nouveau téléphone dans l'onglet 2 puis générez la licence.")
    }

    private fun onExportFile(isCsv: Boolean) {
        val chooser = JFileChooser(vaultDir).apply {
            selectedFile = File(if (isCsv) "tangary_licences.csv" else "tangary_licences.json")
        }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return
        runCatching {
            if (isCsv) registryStore.exportToCsv(chooser.selectedFile)
            else registryStore.exportToJson(chooser.selectedFile)
            showInfo("Export enregistré : ${chooser.selectedFile.absolutePath}")
        }.onFailure { showError(it.message ?: "Erreur export.") }
    }

    private fun refreshVaultUiState() {
        val v = loadedVault
        if (v == null) {
            vaultStatusLabel.text = if (defaultVaultFile.exists()) {
                "Coffre détecté mais verrouillé : ${defaultVaultFile.absolutePath}"
            } else {
                "Aucun coffre configuré. Générez une paire de clés ECDSA P-256."
            }
            publicKeyShaLabel.text = "Empreinte clé publique : —"
            publicKeyArea.text = ""
        } else {
            vaultStatusLabel.text = "Coffre DÉVERROUILLÉ • Algorithme ECDSA P-256 (secp256r1)"
            publicKeyShaLabel.text = "Empreinte clé publique (SHA-256) : ${v.publicKeySha256}"
            publicKeyArea.text = v.publicKeySpkiBase64
        }
    }

    private fun refreshHistoryTable() {
        currentRecords = registryStore.loadAll()
        tableModel.rowCount = 0
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.FRANCE)
        currentRecords.forEach { rec ->
            val note = rec.statusReason ?: rec.replacesLicenseId?.let { "Remplace $it" }.orEmpty()
            tableModel.addRow(
                arrayOf(
                    rec.licenseId,
                    rec.installId,
                    rec.deviceFingerprint.take(12) + "…",
                    rec.clientLabel,
                    rec.status,
                    fmt.format(Date(rec.issuedAtMillis)),
                    note
                )
            )
        }
    }

    private fun selectedRecord(): IssuedLicenseRecord? {
        val row = historyTable.selectedRow
        if (row < 0 || row >= currentRecords.size) {
            showError("Sélectionnez une ligne dans l'historique.")
            return null
        }
        return currentRecords[row]
    }

    private fun promptPassphrase(prompt: String): String? {
        val field = JPasswordField(24)
        val res = JOptionPane.showConfirmDialog(
            this,
            arrayOf(prompt, field),
            "Sécurité coffre propriétaire",
            JOptionPane.OK_CANCEL_OPTION
        )
        if (res != JOptionPane.OK_OPTION) return null
        return String(field.password)
    }

    private fun copyText(text: String) {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    }

    private fun showInfo(msg: String) {
        JOptionPane.showMessageDialog(this, msg, "TANGARY Propriétaire", JOptionPane.INFORMATION_MESSAGE)
    }

    private fun showError(msg: String) {
        JOptionPane.showMessageDialog(this, msg, "Erreur", JOptionPane.ERROR_MESSAGE)
    }
}
