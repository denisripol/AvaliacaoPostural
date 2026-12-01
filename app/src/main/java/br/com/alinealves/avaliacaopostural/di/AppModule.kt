package br.com.alinealves.avaliacaopostural.di

import android.content.Context
import br.com.alinealves.avaliacaopostural.domain.common.InfoApp
import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.common.RelogioSistema
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideRelogio(): Relogio = RelogioSistema()

    /** Versão instalada (versionName + versionCode), gravada na aprovação e no laudo. */
    @Provides
    @Singleton
    fun provideInfoApp(@ApplicationContext context: Context): InfoApp {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val versao = "${info.versionName} (${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)})"
        return object : InfoApp {
            override val versaoApp: String = versao
        }
    }
}
