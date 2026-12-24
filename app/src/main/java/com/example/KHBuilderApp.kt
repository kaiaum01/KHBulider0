package com.example

import android.app.Application
import com.example.data.CatalogRepository
import com.example.data.ProjectRepository

class KHBuilderApp : Application() {
    lateinit var catalogRepository: CatalogRepository
        private set
    lateinit var projectRepository: ProjectRepository
        private set

    override fun onCreate() {
        super.onCreate()
        catalogRepository = CatalogRepository(this)
        projectRepository = ProjectRepository(this)
    }
}
