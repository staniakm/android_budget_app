package com.example.internetapi.models

import java.math.BigDecimal

data class AccountOperation(
    val id: Long,
    val date: String,
    val value: BigDecimal,
    val account: Int,
    val type: String,
    /** Shop name or income description; missing on an older server. */
    val name: String? = null
)
