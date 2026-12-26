import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react';
import { Bus, ToastItem } from '../types/transit';
import {session} from './backend';

export interface BusTelemetrySnapshot {
  x: number;
  y: number;
  etaMinutes: number | null;
  telemetrySource: Bus['telemetrySource'];
  lastPing: string;
}

interface TelemetryContextValue {
  telemetryMap: Record<string, BusTelemetrySnapshot>;
  refreshBusPositions: () => void;
  refreshBusEta: (id: string) => void;
  resetTelemetry: () => void;
}

const TelemetryContext = createContext<TelemetryContextValue | null>(null);

interface TelemetryProviderProps {
  refresh:()=>Promise<void>;
  buses: Bus[];
  activeSchoolId: string;
  telemetryStreamEnabled: boolean;
  addToast: (message: string, variant?: ToastItem['variant']) => void;
  children: React.ReactNode;
}

export function mergeBusTelemetry(
  bus: Bus,
  telemetryMap: Record<string, BusTelemetrySnapshot>
): Bus {
  const snap = telemetryMap[bus.id];
  if (!snap) return bus;
  return {
    ...bus,
    x: snap.x,
    y: snap.y,
    etaMinutes: snap.etaMinutes,
    telemetrySource: snap.telemetrySource,
    lastPing: snap.lastPing,
  };
}

export const TelemetryProvider: React.FC<TelemetryProviderProps> = ({
  refresh,addToast,children
})=>{
  const value=useMemo(()=>{
    const reload=()=>refresh().catch(error=>addToast(error.message,'error'));
    return {telemetryMap:{},refreshBusPositions:reload,refreshBusEta:reload,resetTelemetry:()=>{}};
  },[refresh,addToast]);
  return <TelemetryContext.Provider value={value}>{children}</TelemetryContext.Provider>;
};

export function useBusTelemetry(): TelemetryContextValue {
  const ctx = useContext(TelemetryContext);
  if (!ctx) {
    throw new Error('useBusTelemetry must be used within TelemetryProvider');
  }
  return ctx;
}
