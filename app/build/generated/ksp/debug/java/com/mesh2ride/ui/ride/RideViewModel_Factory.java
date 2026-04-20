package com.mesh2ride.ui.ride;

import android.content.Context;
import com.mesh2ride.data.SettingsRepository;
import com.mesh2ride.osmand.OsmAndBridge;
import com.mesh2ride.service.MeshtasticServiceClient;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata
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
public final class RideViewModel_Factory implements Factory<RideViewModel> {
  private final Provider<Context> contextProvider;

  private final Provider<MeshtasticServiceClient> meshtasticClientProvider;

  private final Provider<OsmAndBridge> osmAndBridgeProvider;

  private final Provider<SettingsRepository> settingsRepositoryProvider;

  public RideViewModel_Factory(Provider<Context> contextProvider,
      Provider<MeshtasticServiceClient> meshtasticClientProvider,
      Provider<OsmAndBridge> osmAndBridgeProvider,
      Provider<SettingsRepository> settingsRepositoryProvider) {
    this.contextProvider = contextProvider;
    this.meshtasticClientProvider = meshtasticClientProvider;
    this.osmAndBridgeProvider = osmAndBridgeProvider;
    this.settingsRepositoryProvider = settingsRepositoryProvider;
  }

  @Override
  public RideViewModel get() {
    return newInstance(contextProvider.get(), meshtasticClientProvider.get(), osmAndBridgeProvider.get(), settingsRepositoryProvider.get());
  }

  public static RideViewModel_Factory create(Provider<Context> contextProvider,
      Provider<MeshtasticServiceClient> meshtasticClientProvider,
      Provider<OsmAndBridge> osmAndBridgeProvider,
      Provider<SettingsRepository> settingsRepositoryProvider) {
    return new RideViewModel_Factory(contextProvider, meshtasticClientProvider, osmAndBridgeProvider, settingsRepositoryProvider);
  }

  public static RideViewModel newInstance(Context context, MeshtasticServiceClient meshtasticClient,
      OsmAndBridge osmAndBridge, SettingsRepository settingsRepository) {
    return new RideViewModel(context, meshtasticClient, osmAndBridge, settingsRepository);
  }
}
