package com.mesh2ride.service;

import com.mesh2ride.data.SettingsRepository;
import com.mesh2ride.osmand.OsmAndBridge;
import dagger.MembersInjector;
import dagger.internal.DaggerGenerated;
import dagger.internal.InjectedFieldSignature;
import dagger.internal.QualifierMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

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
public final class RideTrackingService_MembersInjector implements MembersInjector<RideTrackingService> {
  private final Provider<MeshtasticServiceClient> meshtasticClientProvider;

  private final Provider<OsmAndBridge> osmAndBridgeProvider;

  private final Provider<SettingsRepository> settingsRepositoryProvider;

  public RideTrackingService_MembersInjector(
      Provider<MeshtasticServiceClient> meshtasticClientProvider,
      Provider<OsmAndBridge> osmAndBridgeProvider,
      Provider<SettingsRepository> settingsRepositoryProvider) {
    this.meshtasticClientProvider = meshtasticClientProvider;
    this.osmAndBridgeProvider = osmAndBridgeProvider;
    this.settingsRepositoryProvider = settingsRepositoryProvider;
  }

  public static MembersInjector<RideTrackingService> create(
      Provider<MeshtasticServiceClient> meshtasticClientProvider,
      Provider<OsmAndBridge> osmAndBridgeProvider,
      Provider<SettingsRepository> settingsRepositoryProvider) {
    return new RideTrackingService_MembersInjector(meshtasticClientProvider, osmAndBridgeProvider, settingsRepositoryProvider);
  }

  @Override
  public void injectMembers(RideTrackingService instance) {
    injectMeshtasticClient(instance, meshtasticClientProvider.get());
    injectOsmAndBridge(instance, osmAndBridgeProvider.get());
    injectSettingsRepository(instance, settingsRepositoryProvider.get());
  }

  @InjectedFieldSignature("com.mesh2ride.service.RideTrackingService.meshtasticClient")
  public static void injectMeshtasticClient(RideTrackingService instance,
      MeshtasticServiceClient meshtasticClient) {
    instance.meshtasticClient = meshtasticClient;
  }

  @InjectedFieldSignature("com.mesh2ride.service.RideTrackingService.osmAndBridge")
  public static void injectOsmAndBridge(RideTrackingService instance, OsmAndBridge osmAndBridge) {
    instance.osmAndBridge = osmAndBridge;
  }

  @InjectedFieldSignature("com.mesh2ride.service.RideTrackingService.settingsRepository")
  public static void injectSettingsRepository(RideTrackingService instance,
      SettingsRepository settingsRepository) {
    instance.settingsRepository = settingsRepository;
  }
}
