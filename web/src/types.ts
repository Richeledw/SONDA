export type Lang = 'es' | 'en';
export type PlatformView = 'pc' | 'mobile';

export interface DesktopReleaseData {
  tagName: string;
  versionName: string;
  notes?: string;
  platforms?: {
    'windows-x64'?: {
      asset?: string;
      url?: string;
      size?: number;
      sha256?: string;
      portableAsset?: string;
      portableUrl?: string;
      portableSize?: number;
      portableSha256?: string;
    };
    'linux-x64'?: {
      asset?: string;
      url?: string;
    };
    macos?: {
      asset?: string;
      url?: string;
    };
  };
}

export interface AndroidReleaseData {
  tagName: string;
  versionName?: string;
  apkUrl?: string;
  size?: number;
  sha256?: string;
  notes?: string;
}
