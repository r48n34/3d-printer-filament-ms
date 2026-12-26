import type {
    AdjustmentRecord,
    LedgerEntry,
    PrintRecord,
    Spool,
} from "../types";

export const getPrintTotal = (
    record: Pick<PrintRecord, "quantity" | "gramsPerItem">,
) => Math.round(record.quantity * record.gramsPerItem * 100) / 100;

export const getEstimatedPrintCost = (
    spool: Pick<Spool, "initialWeightG" | "purchasePrice">,
    record: Pick<PrintRecord, "quantity" | "gramsPerItem">,
) => {
    if (spool.purchasePrice === undefined || spool.initialWeightG <= 0)
        return undefined;
    return (
        Math.round(
            ((spool.purchasePrice * getPrintTotal(record)) /
                spool.initialWeightG) *
                10000,
        ) / 10000
    );
};

export const getLedgerEntries = (
    prints: PrintRecord[],
    adjustments: AdjustmentRecord[],
): LedgerEntry[] =>
    [
        ...prints.map((record) => ({
            type: "print" as const,
            occurredAt: record.printedAt,
            record,
        })),
        ...adjustments.map((record) => ({
            type: "adjustment" as const,
            occurredAt: record.adjustedAt,
            record,
        })),
    ].sort((left, right) => {
        const byOccurrence = left.occurredAt.localeCompare(right.occurredAt);
        if (byOccurrence !== 0) return byOccurrence;
        const byCreation = left.record.createdAt.localeCompare(
            right.record.createdAt,
        );
        if (byCreation !== 0) return byCreation;
        return left.record.id.localeCompare(right.record.id);
    });

export const calculateBalance = (
    spool: Pick<Spool, "initialWeightG">,
    prints: PrintRecord[],
    adjustments: AdjustmentRecord[],
) => {
    let balance = spool.initialWeightG;

    for (const entry of getLedgerEntries(prints, adjustments)) {
        if (entry.type === "print") {
            balance -= getPrintTotal(entry.record);
            continue;
        }

        const { kind, amountG } = entry.record;
        if (kind === "set") balance = amountG;
        if (kind === "add") balance += amountG;
        if (kind === "remove") balance -= amountG;
    }

    return Math.round(balance * 100) / 100;
};

export const getSpoolBalance = (
    spool: Spool,
    prints: PrintRecord[],
    adjustments: AdjustmentRecord[],
) =>
    calculateBalance(
        spool,
        prints.filter((record) => record.spoolId === spool.id),
        adjustments.filter((record) => record.spoolId === spool.id),
    );

export const getProgressValue = (balance: number, initialWeight: number) => {
    if (initialWeight <= 0) return 0;
    return Math.min(100, Math.max(0, (balance / initialWeight) * 100));
};

/**
 * Unclamped share of the starting weight. Balances can legitimately sit
 * outside 0–100% after stock additions or corrections, so this value keeps
 * the full ratio for readable labels while gauges clamp their arc separately.
 */
export const getStockPercent = (balance: number, initialWeight: number) =>
    initialWeight > 0 ? (balance / initialWeight) * 100 : 0;

export const formatStockPercent = (percent: number) => {
    const rounded = Math.round(Math.abs(percent));
    if (rounded === 0) {
        if (percent < 0) return "−<1%";
        return percent > 0 ? "<1%" : "0%";
    }
    return percent < 0 ? `−${rounded}%` : `${rounded}%`;
};

export const getMaterialName = (spool: Spool) =>
    spool.material === "Other"
        ? spool.customMaterial || "Other"
        : spool.material || "Unspecified";

export const getUniqueBrands = (spools: Array<Pick<Spool, "brand">>) => {
    const seen = new Map<string, string>();
    for (const spool of spools) {
        const trimmed = spool.brand?.trim();
        if (!trimmed) continue;
        const key = trimmed.toLowerCase();
        if (!seen.has(key)) seen.set(key, trimmed);
    }
    return [...seen.values()].sort((left, right) =>
        left.localeCompare(right, undefined, { sensitivity: "base" }),
    );
};
