package com.mesh2ride.service;

import android.content.Context;
import com.mesh2ride.data.SettingsRepository;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class MeshtasticServiceClient_Factory implements Factory<MeshtasticServiceClient> {
  private final Provider<Context> contextProvider;

  private final Provider<SettingsRepository> settingsRepositoryProvider;

  public MeshtasticServiceClient_Factory(Provider<Context> contextProvider,
      Provider<SettingsRepository> settingsRepositoryProvider) {
    this.contextProvider = contextProvider;
    this.settingsRepositoryProvider = settingsRepositoryProvider;
  }

  @Override
  public MeshtasticServiceClient get() {
    return newInstance(contextProvider.get(), settingsRepositoryProvider.get());
  }

  public static MeshtasticServiceClient_Factory create(Provider<Context> contextProvider,
      Provider<SettingsRepository> settingsRepositoryProvider) {
    return new MeshtasticServiceClient_Factory(contextProvider, settingsRepositoryProvider);
  }

  public static MeshtasticServiceClient newInstance(Context context,
      SettingsRepository settingsRepository) {
    return new MeshtasticServiceClient(context, settingsRepository);
  }
}
