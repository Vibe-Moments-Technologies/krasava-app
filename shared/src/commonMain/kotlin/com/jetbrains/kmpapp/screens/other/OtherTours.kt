package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.tour.MiniTour
import com.jetbrains.kmpapp.screens.tour.TourStep

internal object OtherTours {
    val home = MiniTour(
        "other.home", "Другое",
        TourStep("other.resources", "Открой сервисы вуза", "Здесь есть ссылки на личный кабинет, СДО и другие ресурсы МИРЭА."),
        TourStep("other.schedules", "Собери свои расписания", "Добавь группу, преподавателя или аудиторию. Здесь же можно объединить несколько расписаний."),
        TourStep("other.settings", "Настрой приложение", "Выбери тему, измени нижнюю панель или включи напоминания о парах.")
    )
    val resources = MiniTour(
        "other.resources", "Ресурсы университета",
        TourStep("resources.official", "Перейди на сайт", "Сверь адрес в карточке и нажми «Перейти к сервису». Ниже найдёшь личный кабинет и СДО."),
        TourStep("resources.more", "Загляни в каталог", "Открой «Другие ресурсы», чтобы найти контакты университета и студенческие сообщества.")
    )
    val folder = MiniTour(
        "other.resources.folder", "Другие ресурсы",
        TourStep("resources.category", "Выбери раздел", "Открой папку и найди нужную ссылку. Для перехода нажми кнопку под описанием."),
        TourStep("resources.back", "Вернись на уровень выше", "Стрелка вернёт тебя в предыдущую папку или к списку официальных сервисов.")
    )
    val pages = mapOf(
        OtherSubScreen.MANAGE_SCHEDULES to MiniTour(
            "other.schedules", "Мои расписания",
            TourStep("schedules.add", "Добавь расписание", "Через плюс можно найти расписание, создать пустое, соединить несколько или открыть ссылку."),
            TourStep("schedules.sort", "Измени порядок", "Отсортируй список по названию или выбери «Сначала новые», чтобы найти последнее расписание.")
        ),
        OtherSubScreen.SETTINGS to MiniTour(
            "other.settings", "Настройки",
            TourStep("settings.appearance", "Подстрой интерфейс", "Здесь можно сменить тему, переставить разделы на нижней панели и включить экономию заряда."),
            TourStep("settings.schedule", "Настрой расписание", "Выбери размер карточек, цвета занятий и кнопки над расписанием."),
            TourStep("settings.notifications", "Включи напоминания", "Выбери расписание и укажи, за сколько минут до пары тебя предупредить.")
        ),
        OtherSubScreen.APPEARANCE_SETTINGS to MiniTour(
            "other.appearance", "Интерфейс и производительность",
            TourStep("appearance.mode", "Выбери режим", "Выбери светлую или тёмную тему. В режиме «Авто» оформление меняется вместе с темой телефона."),
            TourStep("appearance.themes", "Смени палитру", "Здесь ты найдёшь темы и сможешь отдельно настроить их эффекты."),
            TourStep("appearance.dock", "Оставь нужное под рукой", "Выбери, какие разделы будут доступны с нижней панели.")
        ),
        OtherSubScreen.INTERFACE_SETTINGS to MiniTour(
            "other.dock", "Нижняя панель",
            TourStep("dock.visible", "Расставь разделы", "Меняй порядок стрелками. «Расписание» и «Другое» всегда останутся по краям."),
            TourStep("dock.hidden", "Добавь раздел", "Нажми плюс у нужного раздела. Если все пять мест заняты, сначала освободи одно кнопкой минус.")
        ),
        OtherSubScreen.POWER_SETTINGS to MiniTour(
            "other.power", "Энергосбережение",
            TourStep("power.mode", "Выбери режим экономии", "Экономия ставит на паузу эффекты и фоновое обновление. Напоминания продолжат работать."),
            TourStep("power.banners", "Настрой баннеры", "Выключи автолистание, если хочешь листать баннеры в разделе «Другое» только вручную.")
        ),
        OtherSubScreen.ICON_PICKER to MiniTour(
            "other.icon", "Иконка приложения",
            TourStep("icon.current", "Проверь выбор", "Галочка отмечает значок, который ты выбрал для главного экрана телефона."),
            TourStep("icon.alternative", "Смени значок", "Нажми на другую карточку. Чтобы вернуть прежний значок, выбери его снова.")
        ),
        OtherSubScreen.THEMED_THEMES to MiniTour(
            "other.themes", "Темы и эффекты",
            TourStep("themes.palette", "Попробуй новую тему", "Включи «Сакуру» или другую доступную тему. Для возврата к стандартным цветам выключи активную тему."),
            TourStep("themes.effects", "Подбери эффекты", "Открой этот раздел, чтобы управлять анимациями отдельно от палитры.")
        ),
        OtherSubScreen.THEME_EFFECTS to MiniTour(
            "other.effects", "Эффекты",
            TourStep("effects.snow", "Добавь снег", "В новогодний сезон можно включить снегопад поверх любой темы."),
            TourStep("effects.palette", "Проверь активную тему", "Для глитча выбери «Хэллоуин», для свечения — «Кофе». Во время экономии заряда эффекты на паузе.")
        ),
        OtherSubScreen.SCHEDULE_SETTINGS to MiniTour(
            "other.schedule", "Настройки расписания",
            TourStep("scheduleSettings.cards", "Выбери размер карточек", "В компактном виде поместится больше пар, в расширенном увидишь полные имена и группы."),
            TourStep("scheduleSettings.display", "Настрой список пар", "Здесь можно показать окна между занятиями и включить прокрутку к текущей паре."),
            TourStep("scheduleSettings.buttons", "Выбери цвета и кнопки", "Задай цвета занятий, настрой кнопки в шапке или включи плавающую кнопку сканера QR.")
        ),
        OtherSubScreen.LESSON_COLORS to MiniTour(
            "other.colors", "Цвета занятий",
            TourStep("colors.lecture", "Выбери цвет занятия", "Нажми на строку и выбери оттенок. Он появится и в календаре, и на карточках пар этого типа."),
            TourStep("colors.reset", "Верни исходные цвета", "Эта кнопка сразу сбрасывает твои цвета для всех типов занятий.")
        ),
        OtherSubScreen.HEADER_BUTTONS to MiniTour(
            "other.header", "Кнопки шапки",
            TourStep("header.visible", "Расставь кнопки", "В шапке есть место для трёх кнопок. Измени их порядок стрелками или убери лишнюю кнопкой минус."),
            TourStep("header.hidden", "Закрепи кнопку", "Нажми плюс у нужной кнопки. Если закрепить меню, через него можно открыть остальные действия.")
        ),
        OtherSubScreen.NOTIFICATION_SETTINGS to MiniTour(
            "other.notifications", "Напоминания о парах",
            TourStep("notifications.enable", "Разреши уведомления", "Включи напоминания и дай приложению разрешение, если телефон его запросит."),
            TourStep("notifications.schedule", "Выбери расписание", "Укажи, о каких парах напоминать. Если список пуст, добавь группу в разделе «Мои расписания»."),
            TourStep("notifications.time", "Настрой время", "Выбери, за сколько минут до занятия напомнить о нём. Нажми «Своё», чтобы ввести другое число."),
            TourStep("notifications.widget", "Добавь виджет", "Выбери расписание и подтверди добавление, чтобы видеть пары на главном экране телефона.")
        ),
        OtherSubScreen.SERVICES_SETTINGS to MiniTour(
            "other.services", "Настройки сервисов",
            TourStep("serviceSettings.notes", "Защити конспекты", "Включи подтверждение, чтобы случайно не удалить запись."),
            TourStep("serviceSettings.tasks", "Настрой задачи", "Здесь можно включить планировщик со сроками и перенести задачи на другое устройство.")
        ),
        OtherSubScreen.TASK_SETTINGS to MiniTour(
            "other.tasks", "Настройки задач",
            TourStep("taskSettings.view", "Включи планировщик", "В расширенном режиме можно фильтровать задачи по срокам и сразу открывать список на сегодня."),
            TourStep("taskSettings.transfer", "Сохрани копию", "Нажми «Экспорт» и вставь текст из буфера обмена в файл. Для восстановления используй «Импорт».")
        ),
        OtherSubScreen.DATA_AND_CACHE to MiniTour(
            "other.data", "Данные и память",
            TourStep("storage.usage", "Проверь занятое место", "Сравни объём данных и встроенных карт. Под диаграммой найдёшь расшифровку цветов."),
            TourStep("storage.cache", "Освободи место", "Расписания хранятся на телефоне для доступа без сети. Удали лишние в разделе «Мои расписания».")
        ),
        OtherSubScreen.ADVANCED_SETTINGS to MiniTour(
            "other.advanced", "Дополнительно",
            TourStep("advanced.warnings", "Настрой сообщения", "Выбери, показывать ли предупреждения о VPN и объявления команды поверх расписания."),
            TourStep("advanced.tours", "Управляй мини-турами", "Отключи приглашения на всех страницах или сбрось историю, чтобы пройти туры заново."),
            TourStep("advanced.experiments", "Проверь запасной источник", "Если расписание не находится, здесь можно включить поиск через Mirea Ninja.")
        ),
        OtherSubScreen.EXPERIMENTAL_SETTINGS to MiniTour(
            "other.experiments", "Экспериментальные настройки",
            TourStep("experiments.source", "Резервный поиск", "Включи поиск через Mirea Ninja на случай, если МИРЭА не ответит или ничего не найдёт."),
            TourStep("experiments.toggle", "Верни обычный поиск", "Если заметишь неточности, выключи этот переключатель и повтори поиск.")
        ),
        OtherSubScreen.ABOUT to MiniTour(
            "other.about", "О программе",
            TourStep("about.version", "Проверь версию", "Если сообщаешь об ошибке, укажи версию под названием приложения."),
            TourStep("about.contacts", "Свяжись с командой", "Напиши на почту, задай вопрос боту в Telegram или создай задачу на GitHub.")
        ),
        OtherSubScreen.TEAM to MiniTour(
            "other.team", "Команда проекта",
            TourStep("team.department", "Найди участника", "Участники сгруппированы по отделам. Под именем указано, чем человек занимается в проекте."),
            TourStep("team.member", "Открой профиль", "Нажми на кнопку GitHub под именем. Если указана почта, по нажатию на адрес откроется почтовое приложение.")
        ),
        OtherSubScreen.LICENSES to MiniTour(
            "other.licenses", "Лицензии и источники",
            TourStep("licenses.app", "Открой лицензию", "Нажми на GNU GPL v3, чтобы прочитать условия использования и распространения приложения."),
            TourStep("licenses.sources", "Проверь источники", "Отсюда можно перейти к расписанию МИРЭА или открыть исходные схемы корпусов."),
            TourStep("licenses.privacy", "Узнай об обработке данных", "Открой политику конфиденциальности, чтобы узнать, как приложение работает с данными.")
        ),
        OtherSubScreen.DEBUG_SETTINGS to MiniTour(
            "other.debug", "Отладка",
            TourStep("debug.options", "Проверь параметры", "В «Режимах и темах» можно имитировать работу без сети. В «Диагностике» видно, включена ли отправка отчётов."),
            TourStep("debug.actions", "Выбери проверку", "«Тестовые действия» помогут проверить связь. В «Хранилище» можно узнать размер кеша.")
        ),
        OtherSubScreen.DEBUG_MODES to MiniTour(
            "other.debug.modes", "Режимы и темы",
            TourStep("debug.offline", "Проверь работу без сети", "Включи имитацию, чтобы проверить сохранённые данные. После проверки выключи её."),
            TourStep("debug.coordinates", "Найди точку на плане", "Включи координатную плоскость и коснись нужного места на карте, чтобы увидеть координаты SVG.")
        ),
        OtherSubScreen.DEBUG_INFO to MiniTour(
            "other.debug.info", "Диагностика",
            TourStep("debug.feed", "Проверь источник версий", "В стабильной сборке приложение проверяет обновления только по официальному источнику."),
            TourStep("debug.diagnostics", "Проверь отправку отчётов", "Диагностика отправляет отчёты об ошибках в Better Stack. В некоторых сборках её нельзя отключить.")
        ),
        OtherSubScreen.DEBUG_TESTS to MiniTour(
            "other.debug.tests", "Тестовые действия",
            TourStep("debug.connection", "Проверь связь", "Для запуска тестов нужен код. Проверка связи отправляет тестовое событие в Better Stack."),
            TourStep("debug.review", "Проверь условия показа", "Сверь число запусков и источник установки, чтобы понять, когда появится просьба об отзыве.")
        ),
        OtherSubScreen.DEBUG_STORAGE to MiniTour(
            "other.debug.storage", "Хранилище",
            TourStep("debug.cache", "Очистка кеша", "Сохранённые группы и настройки останутся. Для повторной загрузки пар понадобится интернет."),
            TourStep("debug.reset", "Осторожно со сбросом", "После подтверждения приложение удалит расписания, задачи и конспекты. Сохрани важные данные заранее.")
        )
    )
}
