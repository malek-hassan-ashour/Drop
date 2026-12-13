package com.junkfood.seal.ui.common

import android.net.Uri

object Route {

    const val HOME = "home"
    const val DOWNLOADS = "download_history"
    const val PLAYLIST = "playlist"
    const val SETTINGS = "settings"
    const val FORMAT_SELECTION = "format"
    const val TASK_LIST = "task_list"
    const val TASK_LOG = "task_log"

    const val SETTINGS_PAGE = "settings_page"

    const val APPEARANCE = "appearance"
    const val INTERACTION = "interaction"
    const val GENERAL_DOWNLOAD_PREFERENCES = "general_download_preferences"
    const val ABOUT = "about"
    const val DOWNLOAD_DIRECTORY = "download_directory"
    const val CREDITS = "credits"
    const val LANGUAGES = "languages"
    const val TEMPLATE = "template"
    const val TEMPLATE_EDIT = "template_edit"
    const val DARK_THEME = "dark_theme"
    const val DOWNLOAD_QUEUE = "queue"
    const val DOWNLOAD_FORMAT = "download_format"
    const val NETWORK_PREFERENCES = "network_preferences"
    const val COOKIE_PROFILE = "cookie_profile"
    const val COOKIE_GENERATOR_WEBVIEW = "cookie_webview"
    const val SUBTITLE_PREFERENCES = "subtitle_preferences"
    const val AUTO_UPDATE = "auto_update"
    const val TROUBLESHOOTING = "troubleshooting"

    const val ONBOARDING = "onboarding"
    const val ENGINE_INFO = "engine_info"
    const val DOWNLOAD_DETAIL = "download_detail"
    const val VIDEO_PLAYER = "video_player"
    const val AUDIO_PLAYER = "audio_player"

    const val TASK_HASHCODE = "task_hashcode"
    const val TASK_ID = "task_id"
    const val TEMPLATE_ID = "template_id"
    const val MEDIA_PATH = "media_path"
    const val MEDIA_TITLE = "media_title"

    const val DOWNLOAD_DETAIL_ROUTE = "$DOWNLOAD_DETAIL?$TASK_ID={$TASK_ID}"
    const val VIDEO_PLAYER_ROUTE = "$VIDEO_PLAYER?$MEDIA_PATH={$MEDIA_PATH}&$MEDIA_TITLE={$MEDIA_TITLE}"
    const val AUDIO_PLAYER_ROUTE = "$AUDIO_PLAYER?$MEDIA_PATH={$MEDIA_PATH}&$MEDIA_TITLE={$MEDIA_TITLE}"

    fun downloadDetailRoute(taskId: String = ""): String =
        "$DOWNLOAD_DETAIL?$TASK_ID=${if (taskId.isBlank()) "" else Uri.encode(taskId)}"

    fun videoPlayerRoute(path: String, title: String): String =
        "$VIDEO_PLAYER?$MEDIA_PATH=${if (path.isBlank()) "" else Uri.encode(path)}&$MEDIA_TITLE=${if (title.isBlank()) "" else Uri.encode(title)}"

    fun audioPlayerRoute(path: String = "", title: String = ""): String =
        "$AUDIO_PLAYER?$MEDIA_PATH=${if (path.isBlank()) "" else Uri.encode(path)}&$MEDIA_TITLE=${if (title.isBlank()) "" else Uri.encode(title)}"
}

infix fun String.arg(arg: String) = "$this/{$arg}"

infix fun String.id(id: Int) = "$this/$id"
