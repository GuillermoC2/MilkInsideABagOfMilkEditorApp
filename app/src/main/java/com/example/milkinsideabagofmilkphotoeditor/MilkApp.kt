package com.example.milkinsideabagofmilkphotoeditor

import android.app.Application
import android.content.Context
import com.example.milkinsideabagofmilkphotoeditor.di.AppContainer

class MilkApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as MilkApp).container
