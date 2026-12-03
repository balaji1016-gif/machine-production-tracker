export interface ProductionEntry {
  entryId?: string;
  machineId: string;
  shiftDate: string;
  hour: number;
  producedQty: number;
  rejectedQty: number;
}
