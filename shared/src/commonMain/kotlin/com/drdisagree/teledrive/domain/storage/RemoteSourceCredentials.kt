package com.drdisagree.teledrive.domain.storage

import kotlinx.serialization.Serializable

@Serializable
data class S3CredentialsConfig(
    val endpointUrl: String,
    val region: String = "us-east-1",
    val bucket: String,
    val accessKey: String,
    val secretKey: String,
    val pathStyle: Boolean = true,
    val basePrefix: String = ""
)

@Serializable
data class WebDavCredentialsConfig(
    val baseUrl: String,
    val username: String = "",
    val password: String = "",
    val rootPath: String = ""
)

@Serializable
data class SmbCredentialsConfig(
    val host: String,
    val port: Int = 445,
    val shareName: String,
    val domain: String = "",
    val username: String = "",
    val password: String = "",
    val rootPath: String = ""
)

@Serializable
data class SftpCredentialsConfig(
    val host: String,
    val port: Int = 22,
    val username: String,
    val password: String = "",
    val privateKeyPem: String = "",
    val rootPath: String = "/"
)
