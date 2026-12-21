package com.rubp.whattoeat.server.core.text

import java.util.Locale

fun String.normalizeName(): String = trim().lowercase(Locale.ROOT)
