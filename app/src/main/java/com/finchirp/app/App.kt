package com.finchirp.app

import android.app.Application
import com.finchirp.app.data.Repo

class App : Application() {
    val repo: Repo by lazy { Repo(this) }
}
