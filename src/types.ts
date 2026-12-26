export const MATERIALS = [
    "PLA",
    "PLA+",
    "PLA Matte",
    "PLA Silk",
    "PLA-CF",
    "PETG",
    "PETG-CF",
    "PCTG",
    "TPU",
    "TPE",
    "ABS",
    "ASA",
    "Nylon (PA)",
    "PA-CF",
    "PC",
    "HIPS",
    "PVA",
    "PP",
    "Wood-fill",
    "Other",
] as const;

export type Material = (typeof MATERIALS)[number];

export interface Spool {
    id: string;
    name: string;
    initialWeightG: number;
    material?: Material;
    customMaterial?: string;
    color?: string;
    brand?: string;
    labels?: string[];
    purchaseDate?: string;
    purchasePrice?: number;
    purchaseCurrency?: string;
    notes?: string;
    archivedAt?: string;
    createdAt: string;
    updatedAt: string;
}

export interface PrintRecord {
    id: string;
    spoolId: string;
    projectName: string;
    quantity: number;
    gramsPerItem: number;
    printedAt: string;
    notes?: string;
    amsPrintId?: string;
    createdAt: string;
    updatedAt: string;
}

export interface AmsGroup {
    id: string;
    name: string;
    spoolIds: string[];
    notes?: string;
    createdAt: string;
    updatedAt: string;
}

export type AdjustmentKind = "add" | "remove" | "set";

export interface AdjustmentRecord {
    id: string;
    spoolId: string;
    kind: AdjustmentKind;
    amountG: number;
    reason: string;
    adjustedAt: string;
    createdAt: string;
    updatedAt: string;
}

export type LedgerEntry =
    | { type: "print"; occurredAt: string; record: PrintRecord }
    | { type: "adjustment"; occurredAt: string; record: AdjustmentRecord };

export interface FilamentBackup {
    app: "spoolbook";
    version: 1;
    exportedAt: string;
    spools: Spool[];
    prints: PrintRecord[];
    adjustments: AdjustmentRecord[];
    amsGroups?: AmsGroup[];
}
