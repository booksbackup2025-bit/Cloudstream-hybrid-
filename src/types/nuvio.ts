export type NuvioThemeMode = 'dark' | 'amoled' | 'light' | 'catppuccin' | 'material-you';
export type PhoneTab = 'home' | 'search' | 'library' | 'settings';
export type PhoneWidth = 360 | 393 | 432;

export interface StremioCatalogItem {
  id: string;
  type: 'MOVIE' | 'SERIES' | 'ANIME' | 'OTHER';
  name: string;
  year?: number | null;
  rating?: number | null;
  poster?: string | null;
  background?: string | null;
  description?: string | null;
  genres?: string[];
  imdbId?: string | null;
  sourceAddonId: string;
  videos?: {
    id: string;
    season?: number | null;
    episode?: number | null;
    title?: string | null;
  }[];
}

export interface StremioCatalogShelf {
  key: string;
  title: string;
  addonName: string;
  items: StremioCatalogItem[];
  error?: string;
  isStale?: boolean;
}

export interface LoadedAddon {
  id: string;
  name: string;
  version: string;
  manifestUrl: string;
  resources: string[];
  catalogs: { type: string; id: string; name: string; supportsSearch: boolean }[];
  enabled: boolean;
  error?: string;
}

export interface CloudStreamExtensionMeta {
  internalName: string;
  name: string;
  version: number;
  authors?: string[];
  description?: string;
  language?: string;
  tvTypes?: string[];
  fileHash?: string;
  status?: number;
  url: string;
}

export interface CloudStreamRepoState {
  url: string;
  name: string;
  description?: string;
  extensions: CloudStreamExtensionMeta[];
  errors: string[];
}
