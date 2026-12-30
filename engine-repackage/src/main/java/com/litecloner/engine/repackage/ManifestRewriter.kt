package com.litecloner.engine.repackage

import com.reandroid.apk.ApkModule
import com.reandroid.arsc.chunk.xml.AndroidManifestBlock
import com.reandroid.arsc.chunk.xml.ResXmlAttribute
import com.reandroid.arsc.chunk.xml.ResXmlElement
import com.reandroid.arsc.value.ValueType
import java.io.File

/**
 * Rewrites binary AndroidManifest.xml inside base/split APKs using REAndroid/ARSCLib.
 * Preserves ZIP structure and native library alignment.
 */
object ManifestRewriter {
    private val COMPONENT_TAGS = setOf(
        "application",
        "activity",
        "activity-alias",
        "service",
        "receiver",
        "provider"
    )

    fun rewriteApk(
        inputApk: File,
        outputApk: File,
        originalPackage: String,
        targetPackage: String,
        displayLabel: String? = null
    ) {
        val apkModule = ApkModule.loadApkFile(inputApk)
        try {
            val manifest: AndroidManifestBlock = apkModule.androidManifest
            val root = manifest.manifestElement
                ?: error("Invalid APK: missing <manifest> element in ${inputApk.name}")

            // 1. Update package name attribute
            manifest.packageName = targetPackage

            // 2. Recursively rewrite component names, authorities, and custom permissions
            rewriteElementRecursive(root, originalPackage, targetPackage, displayLabel)

            manifest.refresh()
            apkModule.writeApk(outputApk)
        } finally {
            apkModule.close()
        }
    }

    private fun rewriteElementRecursive(
        element: ResXmlElement,
        originalPackage: String,
        targetPackage: String,
        displayLabel: String?
    ) {
        val tagName = element.name

        if (tagName in COMPONENT_TAGS) {
            rewriteStringAttribute(element, "name") { raw ->
                PackageNameValidator.toAbsoluteClassName(originalPackage, raw)
            }
        }

        if (tagName == "application" && !displayLabel.isNullOrBlank()) {
            val labelAttr = element.searchAttributeByName("label")
            if (labelAttr != null) {
                labelAttr.setValueAsString(displayLabel)
            }
        }

        if (tagName == "provider") {
            rewriteStringAttribute(element, "authorities") { raw ->
                PackageNameValidator.rewriteAuthorities(originalPackage, targetPackage, raw)
            }
        }

        if (tagName == "permission" || tagName == "uses-permission" || tagName == "permission-group") {
            rewriteStringAttribute(element, "name") { raw ->
                PackageNameValidator.rewritePermissionName(originalPackage, targetPackage, raw)
            }
        }

        // Also update android:permission attribute referencing app-scoped custom permissions
        rewriteStringAttribute(element, "permission") { raw ->
            PackageNameValidator.rewritePermissionName(originalPackage, targetPackage, raw)
        }

        val children = element.getElements()
        while (children.hasNext()) {
            val child = children.next()
            if (child is ResXmlElement) {
                rewriteElementRecursive(child, originalPackage, targetPackage, displayLabel)
            }
        }
    }

    private fun rewriteStringAttribute(
        element: ResXmlElement,
        attrName: String,
        transform: (String) -> String
    ) {
        val attr: ResXmlAttribute = element.searchAttributeByName(attrName) ?: return
        if (attr.valueType != ValueType.STRING) return
        val current = attr.valueAsString ?: return
        val updated = transform(current)
        if (updated != current) {
            attr.setValueAsString(updated)
        }
    }
}
