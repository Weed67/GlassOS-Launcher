package com.glassos.launcher

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.desktopDataStore by preferencesDataStore(
    name = "glassos_desktop"
)

sealed class DesktopItem {

    data class App(
        val packageName: String
    ) : DesktopItem()

    data class Folder(
        val id: String,
        val name: String,
        val apps: List<String>
    ) : DesktopItem()

    object Empty : DesktopItem()
}

data class DesktopState(
    val pages: List<List<DesktopItem>> = emptyList(),
    val dock: List<String> = emptyList(),
    val hidden: List<String> = emptyList()
)

object DesktopStore {

    private val STATE_KEY =
        stringPreferencesKey("desktop_state")

    fun observe(context: Context): Flow<DesktopState> {
        return context.desktopDataStore.data.map { preferences ->
            val json = preferences[STATE_KEY]
            if (json.isNullOrBlank()) {
                DesktopState()
            } else {
                decode(json)
            }
        }
    }

    suspend fun load(context: Context): DesktopState {
        return observe(context).first()
    }

    suspend fun save(
        context: Context,
        state: DesktopState
    ) {
        context.desktopDataStore.edit { preferences ->
            preferences[STATE_KEY] = encode(state)
        }
    }

    suspend fun clear(context: Context) {
        context.desktopDataStore.edit { preferences ->
            preferences.remove(STATE_KEY)
        }
    }

    private fun encode(state: DesktopState): String {
        val root = JSONObject()
        root.put("version", 1)

        val pagesArray = JSONArray()

        state.pages.forEach { page ->
            val pageArray = JSONArray()

            page.forEach { item ->
                val itemJson = JSONObject()

                when (item) {
                    is DesktopItem.App -> {
                        itemJson.put("type", "app")
                        itemJson.put("package", item.packageName)
                    }

                    is DesktopItem.Empty -> {
                        itemJson.put("type", "empty")
                    }

                    is DesktopItem.Folder -> {
                        itemJson.put("type", "folder")
                        itemJson.put("id", item.id)
                        itemJson.put("name", item.name)

                        val appsArray = JSONArray()
                        item.apps.forEach {
                            appsArray.put(it)
                        }

                        itemJson.put("apps", appsArray)
                    }
                }

                pageArray.put(itemJson)
            }

            pagesArray.put(pageArray)
        }

        root.put("pages", pagesArray)

        val dockArray = JSONArray()
        state.dock.forEach {
            dockArray.put(it)
        }

        root.put("dock", dockArray)
        root.put("hidden", JSONArray(state.hidden))

        return root.toString()
    }

    private fun decode(json: String): DesktopState {
        return try {
            val root = JSONObject(json)

            val pages = mutableListOf<List<DesktopItem>>()
            val pagesArray = root.optJSONArray("pages")
                ?: JSONArray()

            for (i in 0 until pagesArray.length()) {
                val pageArray = pagesArray.optJSONArray(i)
                    ?: continue

                val items = mutableListOf<DesktopItem>()

                for (j in 0 until pageArray.length()) {
                    val item = pageArray.optJSONObject(j)
                        ?: continue

                    when (item.optString("type")) {
                        "empty" -> {
                            items.add(DesktopItem.Empty)
                        }

                        "app" -> {
                            val packageName =
                                item.optString("package")

                            if (packageName.isNotBlank()) {
                                items.add(
                                    DesktopItem.App(packageName)
                                )
                            }
                        }

                        "folder" -> {
                            val id = item.optString("id")
                            val name = item.optString("name")
                            val appsArray =
                                item.optJSONArray("apps")
                                    ?: JSONArray()

                            val folderApps = mutableListOf<String>()

                            for (k in 0 until appsArray.length()) {
                                val packageName =
                                    appsArray.optString(k)

                                if (packageName.isNotBlank()) {
                                    folderApps.add(packageName)
                                }
                            }

                            if (id.isNotBlank()) {
                                items.add(
                                    DesktopItem.Folder(
                                        id = id,
                                        name = name.ifBlank {
                                            "Папка"
                                        },
                                        apps = folderApps
                                    )
                                )
                            }
                        }
                    }
                }

                pages.add(items)
            }

            val dockArray =
                root.optJSONArray("dock") ?: JSONArray()

            val dock = mutableListOf<String>()

            for (i in 0 until dockArray.length()) {
                val packageName = dockArray.optString(i)

                if (packageName.isNotBlank()) {
                    dock.add(packageName)
                }
            }

            val hiddenArray =
                root.optJSONArray("hidden") ?: JSONArray()
            val hidden = (0 until hiddenArray.length())
                .map { hiddenArray.optString(it) }
                .filter { it.isNotBlank() }

            DesktopState(
                pages = pages,
                dock = dock,
                hidden = hidden
            )

        } catch (_: Exception) {
            DesktopState()
        }
    }
}
