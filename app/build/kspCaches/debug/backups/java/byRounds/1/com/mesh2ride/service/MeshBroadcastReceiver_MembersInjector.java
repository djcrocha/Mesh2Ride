package com.mesh2ride.service;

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
public final class MeshBroadcastReceiver_MembersInjector implements MembersInjector<MeshBroadcastReceiver> {
  private final Provider<MeshtasticServiceClient> meshtasticClientProvider;

  public MeshBroadcastReceiver_MembersInjector(
      Provider<MeshtasticServiceClient> meshtasticClientProvider) {
    this.meshtasticClientProvider = meshtasticClientProvider;
  }

  public static MembersInjector<MeshBroadcastReceiver> create(
      Provider<MeshtasticServiceClient> meshtasticClientProvider) {
    return new MeshBroadcastReceiver_MembersInjector(meshtasticClientProvider);
  }

  @Override
  public void injectMembers(MeshBroadcastReceiver instance) {
    injectMeshtasticClient(instance, meshtasticClientProvider.get());
  }

  @InjectedFieldSignature("com.mesh2ride.service.MeshBroadcastReceiver.meshtasticClient")
  public static void injectMeshtasticClient(MeshBroadcastReceiver instance,
      MeshtasticServiceClient meshtasticClient) {
    instance.meshtasticClient = meshtasticClient;
  }
}
