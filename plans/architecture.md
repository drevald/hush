# Hush — архитектура приложения

Приложение для Android, которое временно переводит телефон в режим «Не беспокоить» (или беззвучный) на заданное время и **гарантированно возвращает исходные настройки** по истечении таймера или по команде пользователя.

---

## 1. Назначение и проблема

Ручное переключение в DND решает задачу «заткнуться», но пользователь забывает вернуть настройки обратно. Приложение берёт на себя две вещи:

1. Включение тихого режима на фиксированный интервал (5 / 15 / 30 / 60 минут).
2. Точное восстановление **того состояния, которое было до включения**, а не «звука по умолчанию».

---

## 2. Платформенные ограничения

| Платформа | Возможность | Вывод |
|---|---|---|
| Android | Программное управление DND (`NotificationManager.setInterruptionFilter`) при наличии policy access; `AudioManager.setRingerMode` как fallback | Целевая платформа |
| iOS | Программное включение DND невозможно; только Focus Filter / Shortcuts | Вне scope |
| Symbian, Bada | Платформы закрыты | Вне scope |
| Tizen, KaiOS, HarmonyOS NEXT | Нет рынка / нет API для DND | Вне scope |

**Решение:** только Android, `minSdk 26`, `targetSdk 35`.

---

## 3. Схема компонентов

```mermaid
flowchart TD
    UI[MainScreen Compose] --> SM[SessionManager]
    Tile[QuickSettings Tile] --> SM
    Widget[Glance Widget] --> SM
    Notif[Foreground Notification] --> SM
    SM --> DC[DndController]
    SM --> AM[AlarmManager exact]
    SM --> DS[DataStore session state]
    SM --> DB[Room history]
    DC --> NM[NotificationManager DND]
    DC --> AU[AudioManager ringer fallback]
    AM --> BR[AlarmReceiver]
    BR --> SM
    BOOT[BootReceiver] --> SM
```

### Расшифровка блоков

| Блок | Слой | Роль |
|---|---|---|
| MainScreen Compose | ui | Главный экран: 4 кнопки, индикатор сессии |
| QuickSettings Tile | tile | Плитка в шторке: старт/стоп |
| Glance Widget | widget | Виджет на рабочий стол: 4 кнопки |
| Foreground Notification | service | Обратный отсчёт + кнопка «Снять» |
| SessionManager | domain | Единая точка входа `start(duration)` / `stop()` |
| DndController | data | Работа с системными API, сохранение и восстановление состояния |
| AlarmManager exact | platform | Точный таймер, устойчивый к Doze |
| DataStore | data | Текущая сессия |
| Room history | data | История завершённых сессий |
| NotificationManager DND | platform | Включение «Не беспокоить» |
| AudioManager ringer | platform | Fallback: беззвучный режим |
| AlarmReceiver | service | Обработка истечения таймера |
| BootReceiver | service | Восстановление после перезагрузки |

**Главный принцип:** все поверхности (экран, плитка, виджет, уведомление) обращаются **только** к `SessionManager`. Одно состояние — один владелец.

---

## 4. Структура пакетов

```
com.flumine.hush
├── data
│   ├── dnd        DndController, DndState
│   ├── prefs      SessionStore (DataStore)
│   └── history    Room: SessionEntity, SessionDao, HistoryDatabase
├── domain
│   ├── SessionManager
│   └── model      DndSession, SessionDuration, StopReason
├── service
│   ├── HushForegroundService
│   ├── AlarmReceiver
│   └── BootReceiver
├── tile           HushTileService
├── widget         HushWidget, HushWidgetReceiver
└── ui
    ├── main       MainScreen, MainViewModel
    ├── permissions PermissionsScreen
    ├── settings   SettingsScreen
    ├── history    HistoryScreen
    └── theme      Theme, Color, Type
```

---

## 5. Модель данных

### DndSession (активная сессия, DataStore)

| Поле | Тип | Назначение |
|---|---|---|
| startTime | Long | Время старта, epoch millis |
| durationMinutes | Int | 5 / 15 / 30 / 60 |
| savedRingerMode | Int | `AudioManager` ringer mode до включения |
| savedInterruptionFilter | Int | `NotificationManager` interruption filter до включения |
| usedPolicyAccess | Boolean | Был ли доступ к DND или сработал fallback |

### SessionEntity (история, Room)

| Поле | Тип | Назначение |
|---|---|---|
| id | Long | PK |
| startTime | Long | Начало |
| endTime | Long | Фактическое окончание |
| plannedMinutes | Int | Запланированная длительность |
| stopReason | String | `completed` / `cancelled` / `boot_restored` |

---

## 6. Sequence-диаграммы

### 6.1 Запуск сессии (затыкание)

```mermaid
sequenceDiagram
    actor U as Пользователь
    participant UI as MainScreen или Tile или Widget
    participant SM as SessionManager
    participant DC as DndController
    participant DS as DataStore
    participant AM as AlarmManager
    participant FS as ForegroundService
    participant NM as NotificationManager

    U->>UI: Тап на 15 мин
    UI->>SM: start(15)
    SM->>SM: Проверить активную сессию
    alt Сессия уже идёт
        SM-->>UI: Вернуть ошибку или перезапустить
    else Сессии нет
        SM->>DC: hasPolicyAccess
        DC-->>SM: true или false
        SM->>DC: saveCurrentState
        DC->>NM: getRingerMode и getInterruptionFilter
        DC-->>SM: savedRingerMode и savedFilter
        SM->>DS: Сохранить DndSession
        SM->>DC: enableDnd
        alt Есть policy access
            DC->>NM: setInterruptionFilter(PRIORITY)
        else Нет доступа
            DC->>NM: setRingerMode(SILENT)
        end
        SM->>AM: setExactAndAllowWhileIdle(now + 15 мин)
        SM->>FS: Запустить сервис с таймером
        FS->>NM: Показать уведомление с обратным отсчётом
        SM-->>UI: Сессия активна
    end
```

### 6.2 Снятие сессии (по таймеру или вручную)

```mermaid
sequenceDiagram
    participant TR as AlarmReceiver или кнопка Снять
    participant SM as SessionManager
    participant DC as DndController
    participant DS as DataStore
    participant AM as AlarmManager
    participant FS as ForegroundService
    participant DB as Room history
    participant NM as NotificationManager

    TR->>SM: stop(reason)
    SM->>DS: Прочитать активную DndSession
    DS-->>SM: DndSession
    SM->>AM: cancel(alarm)
    SM->>DC: restoreState(savedRingerMode, savedFilter)
    DC->>NM: setInterruptionFilter(savedFilter)
    DC->>NM: setRingerMode(savedRingerMode)
    SM->>DB: Записать историю (completed или cancelled)
    SM->>DS: Очистить активную сессию
    SM->>FS: Остановить сервис
    FS->>NM: Убрать уведомление
    SM-->>TR: Готово
```

### 6.3 Восстановление после перезагрузки

```mermaid
sequenceDiagram
    participant OS as Система
    participant BR as BootReceiver
    participant SM as SessionManager
    participant DS as DataStore
    participant DC as DndController
    participant AM as AlarmManager

    OS->>BR: BOOT_COMPLETED
    BR->>SM: restoreAfterBoot
    SM->>DS: Прочитать активную сессию
    alt Сессии нет
        SM-->>BR: Ничего не делать
    else Сессия есть
        SM->>SM: Вычислить остаток времени
        alt Время истекло
            SM->>DC: restoreState
            SM->>DS: Очистить сессию
        else Время осталось
            SM->>AM: Переустановить аларм на остаток
            SM->>DC: enableDnd заново
        end
    end
```

---

## 7. Ключевые технические решения

| Решение | Обоснование |
|---|---|
| DND через policy access + fallback на ringer mode | Максимальный эффект там, где есть разрешение; приложение остаётся работоспособным без него |
| Сохранение `ringerMode` и `interruptionFilter` до включения | Возврат именно исходного состояния, а не дефолтного |
| `AlarmManager.setExactAndAllowWhileIdle` вместо WorkManager | WorkManager неточен и убивается Doze; аларм срабатывает точно |
| Foreground service с обратным отсчётом | Видимый таймер, кнопка снятия, устойчивость к убийству процесса |
| BootReceiver с пересчётом остатка | Сессия не «залипает» после перезагрузки |
| Единый SessionManager | Исключает рассинхрон между экраном, плиткой, виджетом и уведомлением |
| Room для истории | Отдельное хранилище, не мешает быстрому DataStore |

### Ограничения, учитываемые при реализации

- Android 15+: `setRingerMode` из фона ограничен — нужен foreground service или активность.
- Android 13+: обязателен `POST_NOTIFICATIONS` для уведомления-таймера.
- Пользователь может отозвать policy access в любой момент — проверка при каждом старте.
- Виджет Glance требует `androidx.glance:glance-appwidget`.

---

## 8. Разрешения в манифесте

| Разрешение | Зачем |
|---|---|
| `android.permission.ACCESS_NOTIFICATION_POLICY` | Управление DND |
| `android.permission.POST_NOTIFICATIONS` | Уведомление-таймер (Android 13+) |
| `android.permission.RECEIVE_BOOT_COMPLETED` | Восстановление после перезагрузки |
| `android.permission.FOREGROUND_SERVICE` | Foreground service |
| `android.permission.FOREGROUND_SERVICE_SPECIAL_USE` | Тип сервиса (Android 14+) |
| `android.permission.SCHEDULE_EXACT_ALARM` | Точный аларм (Android 12+) |

---

## 9. План реализации

1. Инициализировать Android-проект (Kotlin, Jetpack Compose, minSdk 26, targetSdk 35), настроить Gradle, пакет приложения.
2. Спроектировать структуру пакетов: data / domain / ui / service / widget / tile.
3. Реализовать модель состояния: `DndSession`, хранилище на DataStore.
4. Реализовать `DndController`: проверка policy access, включение DND, сохранение исходного состояния, восстановление, fallback на `setRingerMode`.
5. Реализовать `SessionManager`: старт, принудительное снятие, расчёт остатка, единая точка входа.
6. Реализовать точный таймер: `AlarmManager.setExactAndAllowWhileIdle` + `AlarmReceiver`, отмена при ручном снятии.
7. Реализовать foreground service с уведомлением-таймером и кнопкой «Снять».
8. Реализовать `BootReceiver`: восстановление активной сессии после перезагрузки.
9. Собрать главный экран Compose: 4 кнопки, индикатор сессии с остатком, кнопка «Снять сейчас».
10. Сделать экран разрешений: запрос policy access, объяснение, статус, обработка отказа.
11. Сделать экран настроек: какие потоки глушить, поведение по умолчанию, звук/вибро при снятии.
12. Реализовать Quick Settings Tile.
13. Реализовать виджет (Glance): 4 кнопки + индикатор.
14. Реализовать историю сессий: Room + экран списка.
15. Настроить манифест: разрешения, receivers, services, tile.
16. Проверить сценарии: истечение таймера, ручное снятие, перезагрузка, отзыв разрешения, Doze.
17. Добавить иконку, тему, локализацию (ru/en).
18. Собрать debug APK и проверить на устройстве/эмуляторе.

---

## 10. Экспорт в PDF

### Вариант A — расширение VS Code (проще всего)

1. Установить расширение **Markdown PDF** (`yzane.markdown-pdf`).
2. Открыть `plans/architecture.md`.
3. `Ctrl+Shift+P` → **Markdown PDF: Export (pdf)**.
4. PDF появится рядом с файлом.

> Mermaid-блоки расширение по умолчанию не рендерит. Чтобы диаграммы попали в PDF, установите **Markdown Preview Mermaid Support** (`bierner.markdown-mermaid`) и включите в настройках Markdown PDF опцию `markdown-pdf: Mermaid Server` (или используйте вариант B).

### Вариант B — mermaid-cli + pandoc (с диаграммами)

```bash
# 1. Установить инструменты (нужен Node.js и pandoc)
npm install -g @mermaid-js/mermaid-cli
# pandoc: https://pandoc.org/installing.html

# 2. Отрендерить диаграммы в PNG
mmdc -i plans/architecture.md -o plans/architecture-rendered.md

# 3. Сконвертировать в PDF
pandoc plans/architecture-rendered.md -o plans/architecture.pdf --pdf-engine=xelatex -V mainfont="DejaVu Sans"
```

### Вариант C — печать из браузера

1. Открыть `plans/architecture.md` в VS Code.
2. `Ctrl+Shift+V` — предпросмотр (Mermaid отрендерится).
3. `Ctrl+P` → **Print** → **Save as PDF**.

### Вариант D — GitHub / GitLab

Загрузить файл в репозиторий — Mermaid отрендерится автоматически, затем «Print → Save as PDF» из браузера.

---

## 11. Статус реализации

Обновлено 8 ноября 2026.

| Этап | Статус |
|---|---|
| 1–5. Gradle, пакеты, модель, `DndController`, `SessionManager` | готово |
| 6–8. Аларм, foreground-сервис, boot restore | готово |
| 9. Главный экран Compose | готово |
| 10. Экран разрешений | готово: `ui/permissions/PermissionsScreen` (DND, уведомления, точные будильники) |
| 11. Настройки | готово, «звук при снятии» теперь реально звучит |
| 12. Quick Settings Tile | готово: `tile/HushTileService` |
| 13. Виджет Glance | готово: `widget/HushWidget` + `HushWidgetReceiver` |
| 14. История сессий | готово: `ui/history/HistoryScreen` + `HistoryViewModel` |
| 15. Манифест | готово |
| 17. Иконка, тема, локализация | ru + en (`values-en`) |
| 18. Debug APK | собирается, `assembleDebug` + `lintDebug` зелёные |
| 16. Проверка на устройстве/эмуляторе | **не выполнено**: на машине нет драйвера гипервизора для эмулятора, устройство не подключено |

### Известные пробелы

- Настройка «Глушить медиа» сохраняется, но не влияет на воспроизведение: нужен захват аудиофокуса и сохранение громкости `STREAM_MUSIC` в `DndSession`.
- `NotificationActionReceiver` объявлен в манифесте, но не используется: снятие идёт через `ACTION_STOP` у сервиса.
- Виджет показывает время окончания, но не тикает посекундно (обновляется по действиям и при старте/стопе сессии).

