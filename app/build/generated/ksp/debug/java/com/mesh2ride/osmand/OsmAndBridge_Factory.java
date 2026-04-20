package com.mesh2ride.osmand;

import android.content.Context;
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
public final class OsmAndBridge_Factory implements Factory<OsmAndBridge> {
  private final Provider<Context> contextProvider;

  public OsmAndBridge_Factory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public OsmAndBridge get() {
    return newInstance(contextProvider.get());
  }

  public static OsmAndBridge_Factory create(Provider<Context> contextProvider) {
    return new OsmAndBridge_Factory(contextProvider);
  }

  public static OsmAndBridge newInstance(Context context) {
    return new OsmAndBridge(context);
  }
}
