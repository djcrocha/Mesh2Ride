package com.mesh2ride.ui.settings;

import com.mesh2ride.data.SettingsRepository;
import com.mesh2ride.service.MeshtasticServiceClient;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata
@QualifierMetadata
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
public final class SettingsViewModel_Factory implements Factory<SettingsViewModel> {
  private final Provider<SettingsRepository> settingsRepositoryProvider;

  private final Provider<MeshtasticServiceClient> meshtasticClientProvider;

  public SettingsViewModel_Factory(Provider<SettingsRepository> settingsRepositoryProvider,
      Provider<MeshtasticServiceClient> meshtasticClientProvider) {
    this.settingsRepositoryProvider = settingsRepositoryProvider;
    this.meshtasticClientProvider = meshtasticClientProvider;
  }

  @Override
  public SettingsViewModel get() {
    return newInstance(settingsRepositoryProvider.get(), meshtasticClientProvider.get());
  }

  public static SettingsViewModel_Factory create(
      Provider<SettingsRepository> settingsRepositoryProvider,
      Provider<MeshtasticServiceClient> meshtasticClientProvider) {
    return new SettingsViewModel_Factory(settingsRepositoryProvider, meshtasticClientProvider);
  }

  public static SettingsViewModel newInstance(SettingsRepository settingsRepository,
      MeshtasticServiceClient meshtasticClient) {
    return new SettingsViewModel(settingsRepository, meshtasticClient);
  }
}
