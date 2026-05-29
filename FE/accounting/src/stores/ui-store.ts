import { create } from "zustand";

/**
 * Handbook §2.8: global client state (theme, sidebar...) → Zustand.
 * KHÔNG để server state ở đây (server state dùng TanStack Query).
 */
interface UiState {
  sidebarOpen: boolean;
  toggleSidebar: () => void;
  setSidebarOpen: (open: boolean) => void;
}

export const useUiStore = create<UiState>((set) => ({
  sidebarOpen: true,
  toggleSidebar: () => set((state) => ({ sidebarOpen: !state.sidebarOpen })),
  setSidebarOpen: (open) => set({ sidebarOpen: open }),
}));
