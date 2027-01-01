package app.endiq.turtlelauncher.utils

import app.endiq.turtlelauncher.context.TurtleToast
import android.content.Context
import android.widget.Toast
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.task.Task
import app.endiq.turtlelauncher.task.TaskExecutors
import app.endiq.turtlelauncher.utils.file.FileTools
import app.endiq.turtlelauncher.utils.path.PathManager
import org.apache.commons.io.FileUtils
import java.io.File


class CleanUpCache {
    companion object {
        private var isCleaning = false

        @JvmStatic
        fun start(context: Context) {
            if (isCleaning) return
            isCleaning = true

            var totalSize: Long = 0
            var fileCount = 0
            try {
                Task.runTask {
                    val list = PathManager.DIR_CACHE.listFiles()?.let {
                        PathManager.DIR_APP_CACHE.listFiles()?.let { it1 ->
                            getList(it, it1)
                        }
                    }

                    PathManager.FILE_VERSION_LIST.let {
                        val file = File(it)
                        if (file.exists()) list?.add(file)
                    }

                    list?.let{
                        for (file in list) {
                            ++fileCount
                            totalSize += FileUtils.sizeOf(file)
                            FileUtils.deleteQuietly(file)
                        }
                    }
                }.ended(TaskExecutors.getAndroidUI()) {
                    if (fileCount != 0) {
                        TurtleToast.make(context,
                            context.getString(R.string.clear_up_cache_clean_up, FileTools.formatFileSize(totalSize)),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        TurtleToast.make(context,
                            context.getString(R.string.clear_up_cache_not_found),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }.execute()
            } finally {
                isCleaning = false
            }
        }

        private fun getList(vararg filesArray: Array<File>): MutableList<File> {
            val filesList: MutableList<File> = ArrayList()
            for (fileArray in filesArray) {
                filesList.addAll(listOf(*fileArray))
            }

            return filesList
        }
    }
}
