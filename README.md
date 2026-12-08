# Лабораторна робота №5. Двосторонній інтероп Java 25 LTS та Kotlin

## Опис проєкту

Двошаровий мультимовний модуль «Мультивалютний банківський агрегатор та оцінка ризиків».

- **Java-шар** (`ua.kpi.comsys.polyglot.java`): незмінні моделі на `record` з валідацією в компактних
  конструкторах і репозиторій курсів валют, що імітує блокуючий запит до БД.
  Контракт null-safety задано стандартом JSpecify.
- **Kotlin-шар** (`ua.kpi.comsys.polyglot.kotlin`): сервіс пакетної конвертації, що паралельно обробляє
  запити корутинами на диспатчері поверх віртуальних потоків Java 25, та extension-функція для
  Java-репозиторію.
- **Java-клієнт** (`ua.kpi.comsys.java.HybridApp`): викликає Kotlin-код ідіоматично, як звичайний Java API.

## Розрахунок варіанта

Варіант визначається остачею від ділення номера залікової книжки на 3:

V = N mod 3,

де V — номер варіанта, N — номер залікової книжки студента.

N = 4518, тому V = 4518 mod 3 = 0.

Варіант V = 0: «Мультивалютний банківський агрегатор та оцінка ризиків».

## Структура проєкту

```
gradle/libs.versions.toml                    каталог версій
build.gradle.kts, settings.gradle.kts
src/main/java/ua/kpi/comsys/polyglot/java/
    package-info.java                        @NullMarked для всього пакета
    ConversionRequest.java                   record запиту конвертації
    RateFeePolicy.java                       record політики комісії
    JavaRateRepository.java                  репозиторій курсів (@Nullable результат)
src/main/kotlin/ua/kpi/comsys/polyglot/kotlin/
    JavaRateRepositoryExtensions.kt          extension-функція formattedHeader()
    CurrencyRiskProcessor.kt                 корутини на LoomDispatcher + фасад для Java
src/main/java/ua/kpi/comsys/java/
    HybridApp.java                           Java-клієнт (mainClass)
src/test/java/...                            JUnit-тести Java-шару та ABI з боку Java
src/test/kotlin/...                          JUnit-тести Kotlin-сервісу
```

## Алгоритм обробки пакета

Для кожного `ConversionRequest` у списку паралельно (окрема корутина `async` на віртуальному потоці):

1. Шукається курс у `JavaRateRepository.findExchangeRate` (блокує на 150–250 мс).
2. Якщо курс невідомий (`null`), береться `fallbackRate` (оператор Елвіса `?:`).
3. `baseAmount = amount × rate`.
4. Результат: `baseAmount × (1 + feePercent)`, де `feePercent = 0.01`.

Результати збираються через `awaitAll()` у порядку запитів.

## Як реалізовано вимоги

| Вимога | Реалізація |
|---|---|
| Records з компактними конструкторами | `ConversionRequest` (null-перевірки, сума > 0, ISO 4217 код), `RateFeePolicy` (комісія в [0, 1)) |
| Null-safety контракт | JSpecify: `@NullMarked` у `package-info.java`, `@Nullable` на результаті `findExchangeRate` |
| Обов'язкова обробка `null` у Kotlin | Kotlin бачить `findExchangeRate` як `BigDecimal?`. Прапорець `-Xjspecify-annotations=strict` робить порушення помилкою компіляції: без `?: fallbackRate` проєкт не збирається |
| Корутини на віртуальних потоках | `LoomDispatcher = Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`, `coroutineScope` + `async(LoomDispatcher)` + `awaitAll()` |
| Фасад `CompletableFuture` | `convertBatchAsync` через `scope.future { ... }` (міст `kotlinx-coroutines-jdk8`) |
| Дефолтні параметри з Java | `@JvmOverloads` генерує 3 перевантаження `convertBatchAsync` |
| Обробка винятків | `@Throws(IllegalArgumentException::class)`; некоректні аргументи відхиляються синхронно |
| Виклик без `.Companion` | `@JvmStatic fun withDefaultRepository()` і `const val DEFAULT_CLIENT_TIER` у `companion object` |
| Extension-функція з Java | `JavaRateRepositoryExtensionsKt.formattedHeader(repo)` |
| Звільнення ресурсів | `CurrencyRiskProcessor` реалізує `AutoCloseable`; у Java використовується `try-with-resources` |

## Вимоги до середовища

- JDK 25. Java і Kotlin збираються одним toolchain (`jvmToolchain(25)`), ціль байткоду `JVM_25`.
- Kotlin 2.3.20 (перша гілка Kotlin з генерацією байткоду Java 25 — 2.3.x).
- Gradle не потрібно встановлювати: використовується Gradle Wrapper.
- Проєкт слід розміщувати в шляху без кирилиці (наприклад, `C:\dev\polyglot-lab`), інакше тестовий
  процес Gradle на Windows може не знайти скомпільовані класи.

## Запуск тестів

```bash
./gradlew test          # Windows (cmd): gradlew.bat test
```

Звіт: `build/reports/tests/test/index.html`.

Тести покривають валідацію records, поведінку репозиторію, обчислення сум і `fallbackRate`,
паралельність, виконання викликів на віртуальних потоках, синхронну відмову на некоректних
аргументах, а також ABI з боку Java (статичність `*Kt`-методу, перевантаження `@JvmOverloads`,
`throws`-клаузу і статичні члени без `.Companion`).

## Запуск застосунку

```bash
./gradlew run
```

Вивід:

```
=== Java 25 - Kotlin Polyglot Interop Application ===
Extension Result: [PROVIDER: FX-RISK-25]
Processed result; [4191.500000, 293.485800, 2230.080000, 1010.0000]
  100.00 USD -> 4191.50 UAH
  250.50 EUR -> 293.49 USD
  40.00 GBP -> 2230.08 UAH
  1000.00 UAH -> 1010.00 EUR
Batch of 4 requests took 328 ms (each repository call blocks for 150-250 ms)
VIP result with explicit fallback rate: [4191.500000, 293.485800, 2230.080000, 21.2100000]
Rejected invalid call: Fallback rate must be positive, got: 0
```

Пакет із 4 запитів виконується приблизно за час одного запиту (послідовно це тривало б 600–1000 мс),
бо виклики репозиторію йдуть паралельно на віртуальних потоках. Пари UAH→EUR у репозиторії немає,
тому для неї використано `fallbackRate`: 1 за замовчуванням або 0.021 у VIP-виклику.

## Перевірка байткоду (javap)

```bash
./gradlew build
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/*.class | grep "major version"
```

У PowerShell:

```powershell
Get-ChildItem build\classes\kotlin\main\ua\kpi\comsys\polyglot\kotlin\*.class |
    ForEach-Object { "$($_.Name): " + (javap -v $_.FullName | Select-String "major version") }
```

Результат (усі Kotlin- і Java-класи зібрано у байткод Java 25):

```
CurrencyRiskProcessor$Companion.class:   major version: 69
CurrencyRiskProcessor$convertBatchAsync$1.class:   major version: 69
CurrencyRiskProcessor$processBatchConversions$2$1$1.class:   major version: 69
CurrencyRiskProcessor$processBatchConversions$2.class:   major version: 69
CurrencyRiskProcessor.class:   major version: 69
JavaRateRepositoryExtensionsKt.class:   major version: 69
HybridApp.class:   major version: 69
ConversionRequest.class:   major version: 69
JavaRateRepository.class:   major version: 69
package-info.class:   major version: 69
RateFeePolicy.class:   major version: 69
```

`javap -p` для `CurrencyRiskProcessor` показує три перевантаження `convertBatchAsync`
(`@JvmOverloads`) з `throws java.lang.IllegalArgumentException` (`@Throws`), статичну фабрику
`withDefaultRepository()` (`@JvmStatic`) і статичну константу `DEFAULT_CLIENT_TIER` (`const val`).

## Автор

ІО-45 Якубовська Ольга Василівна