import { TurboModuleRegistry, type TurboModule } from 'react-native';

interface SourceCodeModule extends TurboModule {
  getConstants(): { scriptURL?: string | null };
}

/**
 * True when a debug build is running the JS bundle embedded in the app instead of
 * one served by Metro.
 *
 * Debug builds for a physical iOS device embed a bundle and fall back to it when
 * the app can't reach Metro. Metro only listens on localhost by default, so that is
 * the normal case on a device. The app then runs the JS from build time and ignores
 * later edits, with no error, so the home screen shows a notice when this is true.
 */
export function isRunningEmbeddedDebugBundle(): boolean {
  if (!__DEV__) {
    return false;
  }
  const scriptURL =
    TurboModuleRegistry.get<SourceCodeModule>('SourceCode')?.getConstants()
      .scriptURL;
  return scriptURL != null && !/^https?:\/\//.test(scriptURL);
}
