import * as z from "zod";

import { db } from "../db";
import { type FilamentBackup, MATERIALS } from "../types";

const optionalText = z.string().optional();

const spoolSchema = z.object({
    id: z.string().min(1),
    name: z.string().min(1),
    initialWeightG: z.number().positive(),
    material: z.enum(MATERIALS).optional(),
    customMaterial: optionalText,
    color: optionalText,
    brand: optionalText,
    labels: z.array(z.string()).optional(),
    purchaseDate: optionalText,
    purchasePrice: z.number().nonnegative().optional(),
    purchaseCurrency: optionalText,
    notes: optionalText,
    archivedAt: optionalText,
    createdAt: z.string().min(1),
    updatedAt: z.string().min(1),
});

const printSchema = z.object({
    id: z.string().min(1),
    spoolId: z.string().min(1),
    projectName: z.string().min(1),
    quantity: z.number().int().positive(),
    gramsPerItem: z.number().positive(),
    printedAt: z.string().min(1),
    notes: optionalText,
    amsPrintId: optionalText,
    createdAt: z.string().min(1),
    updatedAt: z.string().min(1),
});

const amsGroupSchema = z.object({
    id: z.string().min(1),
    name: z.string().min(1),
    spoolIds: z.array(z.string().min(1)).min(1),
    notes: optionalText,
    createdAt: z.string().min(1),
    updatedAt: z.string().min(1),
});

const adjustmentSchema = z.object({
    id: z.string().min(1),
    spoolId: z.string().min(1),
    kind: z.enum(["add", "remove", "set"]),
    amountG: z.number().nonnegative(),
    reason: z.string().min(1),
    adjustedAt: z.string().min(1),
    createdAt: z.string().min(1),
    updatedAt: z.string().min(1),
});

const backupSchema = z.object({
    app: z.literal("spoolbook"),
    version: z.literal(1),
    exportedAt: z.string().min(1),
    spools: z.array(spoolSchema),
    prints: z.array(printSchema),
    adjustments: z.array(adjustmentSchema),
    amsGroups: z.array(amsGroupSchema).optional(),
});

const ensureUniqueIds = (items: Array<{ id: string }>, label: string) => {
    if (new Set(items.map(({ id }) => id)).size !== items.length) {
        throw new Error(`${label} contains duplicate IDs.`);
    }
};

export const parseBackup = (source: string): FilamentBackup => {
    let json: unknown;
    try {
        json = JSON.parse(source);
    } catch {
        throw new Error("This file is not valid JSON.");
    }

    const parsed = backupSchema.safeParse(json);
    if (!parsed.success) {
        throw new Error("This file isn't a valid Spoolbook backup.");
    }
    const backup = parsed.data as FilamentBackup;
    ensureUniqueIds(backup.spools, "The spool list");
    ensureUniqueIds(backup.prints, "The print history");
    ensureUniqueIds(backup.adjustments, "The adjustment list");
    if (backup.amsGroups) {
        ensureUniqueIds(backup.amsGroups, "The AMS group list");
    }

    const spoolIds = new Set(backup.spools.map(({ id }) => id));
    const orphaned = [...backup.prints, ...backup.adjustments].find(
        ({ spoolId }) => !spoolIds.has(spoolId),
    );
    if (orphaned)
        throw new Error("The backup contains history for a missing spool.");

    return backup;
};

export const createBackup = async (): Promise<FilamentBackup> => {
    const amsGroups = await db.amsGroups.toArray();
    return {
        app: "spoolbook",
        version: 1,
        exportedAt: new Date().toISOString(),
        spools: (await db.spools.toArray()).map(
            ({ purchaseCurrency: _ignored, ...spool }) => spool,
        ),
        prints: await db.prints.toArray(),
        adjustments: await db.adjustments.toArray(),
        ...(amsGroups.length > 0 ? { amsGroups } : {}),
    };
};

export const replaceWithBackup = async (backup: FilamentBackup) => {
    await db.transaction(
        "rw",
        db.spools,
        db.prints,
        db.adjustments,
        db.amsGroups,
        async () => {
            await Promise.all([
                db.spools.clear(),
                db.prints.clear(),
                db.adjustments.clear(),
                db.amsGroups.clear(),
            ]);
            await db.spools.bulkAdd(backup.spools);
            await db.prints.bulkAdd(backup.prints);
            await db.adjustments.bulkAdd(backup.adjustments);
            if (backup.amsGroups?.length) {
                await db.amsGroups.bulkAdd(backup.amsGroups);
            }
        },
    );
};

export const downloadBackup = async () => {
    const backup = await createBackup();
    const blob = new Blob([JSON.stringify(backup, null, 2)], {
        type: "application/json",
    });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `spoolbook-backup-${backup.exportedAt.slice(0, 10)}.json`;
    link.click();
    URL.revokeObjectURL(url);
};
