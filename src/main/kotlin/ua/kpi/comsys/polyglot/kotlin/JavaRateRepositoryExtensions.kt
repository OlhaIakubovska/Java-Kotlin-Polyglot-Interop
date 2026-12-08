package ua.kpi.comsys.polyglot.kotlin

import ua.kpi.comsys.polyglot.java.JavaRateRepository

/**
 * Заголовок постачальника курсів для звітів і логів.
 *
 * З Java викликається як статичний метод згенерованого класу:
 * `JavaRateRepositoryExtensionsKt.formattedHeader(repository)`.
 */
fun JavaRateRepository.formattedHeader(): String = "[PROVIDER: ${JavaRateRepository.MODULE_CODE}]"