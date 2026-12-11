package com.kxin.classtable.di

import com.kxin.classtable.application.AndroidScheduleEffects
import com.kxin.classtable.data.ScheduleEffects
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ScheduleEffectsModule {
    @Binds
    abstract fun bindScheduleEffects(effects: AndroidScheduleEffects): ScheduleEffects
}
