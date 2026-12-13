package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.data.presentation.subjectAbbreviation

/**
 * Сокращение названия дисциплины для экрана расписания.
 *
 * Логика живёт в [subjectAbbreviation] — один источник истины:
 * виджетам (Android Glance и iOS Swift-зеркало) и экрану нужно одно и то же
 * поведение, иначе сокращённое название в виджете не совпадёт с приложением.
 */
internal fun abbreviateSubjectName(subject: String): String =
    subjectAbbreviation(subject)
