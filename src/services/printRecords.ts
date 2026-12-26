import { createId, db } from "../db";
import type { AmsGroup, PrintRecord } from "../types";

export interface PrintRecordInput {
    spoolId: string;
    projectName: string;
    quantity: number;
    gramsPerItem: number;
    printedAt: string;
    notes?: string;
}

export interface AmsSpoolSliceInput {
    recordId?: string;
    spoolId: string;
    gramsPerItem: number;
}

export interface AmsPrintInput {
    projectName: string;
    quantity: number;
    printedAt: string;
    notes?: string;
    spools: AmsSpoolSliceInput[];
}

export interface AmsGroupInput {
    name: string;
    spoolIds: string[];
    notes?: string;
}

export const savePrintRecord = async (
    input: PrintRecordInput,
    existing?: PrintRecord,
): Promise<PrintRecord> => {
    const now = new Date().toISOString();
    const record: PrintRecord = {
        id: existing?.id ?? createId(),
        spoolId: input.spoolId,
        projectName: input.projectName.trim(),
        quantity: input.quantity,
        gramsPerItem: input.gramsPerItem,
        printedAt: input.printedAt,
        notes: input.notes?.trim() || undefined,
        amsPrintId: existing?.amsPrintId,
        createdAt: existing?.createdAt ?? now,
        updatedAt: now,
    };

    await db.prints.put(record);
    return record;
};

export const saveAmsPrint = async (
    input: AmsPrintInput,
    existingAmsPrintId?: string,
): Promise<{ amsPrintId: string; records: PrintRecord[] }> => {
    const cleanProject = input.projectName.trim();
    if (!cleanProject) throw new Error("Enter what you printed.");
    if (!Number.isInteger(input.quantity) || input.quantity <= 0) {
        throw new Error("Quantity must be a positive whole number.");
    }
    if (input.spools.length === 0) {
        throw new Error("Add at least one spool to this AMS print.");
    }
    const uniqueSpools = new Set(input.spools.map((item) => item.spoolId));
    if (uniqueSpools.size !== input.spools.length) {
        throw new Error(
            "Each spool can only appear once in the same AMS print.",
        );
    }

    const now = new Date().toISOString();
    const amsPrintId = existingAmsPrintId || createId();
    const cleanNotes = input.notes?.trim() || undefined;

    const saved = await db.transaction("rw", db.prints, async () => {
        const existingRows = existingAmsPrintId
            ? await db.prints
                  .where("amsPrintId")
                  .equals(existingAmsPrintId)
                  .toArray()
            : [];
        const existingById = new Map(
            existingRows.map((record) => [record.id, record]),
        );

        const nextRecords: PrintRecord[] = input.spools.map((slice) => {
            const previous = slice.recordId
                ? existingById.get(slice.recordId)
                : undefined;
            return {
                id: previous?.id ?? createId(),
                spoolId: slice.spoolId,
                projectName: cleanProject,
                quantity: input.quantity,
                gramsPerItem: slice.gramsPerItem,
                printedAt: input.printedAt,
                notes: cleanNotes,
                amsPrintId,
                createdAt: previous?.createdAt ?? now,
                updatedAt: now,
            };
        });

        const nextIds = new Set(nextRecords.map((record) => record.id));
        const removedIds = existingRows
            .filter((record) => !nextIds.has(record.id))
            .map((record) => record.id);

        if (removedIds.length > 0) {
            await db.prints.bulkDelete(removedIds);
        }
        await db.prints.bulkPut(nextRecords);
        return nextRecords;
    });

    return { amsPrintId, records: saved };
};

export const deleteAmsPrint = async (amsPrintId: string): Promise<void> => {
    await db.transaction("rw", db.prints, async () => {
        const rows = await db.prints
            .where("amsPrintId")
            .equals(amsPrintId)
            .toArray();
        if (rows.length > 0) {
            await db.prints.bulkDelete(rows.map((record) => record.id));
        }
    });
};

export const saveAmsGroup = async (
    input: AmsGroupInput,
    existing?: AmsGroup,
): Promise<AmsGroup> => {
    const cleanName = input.name.trim();
    if (!cleanName) throw new Error("Enter a group name.");
    const cleanSpoolIds = [...new Set(input.spoolIds.filter(Boolean))];
    if (cleanSpoolIds.length === 0) {
        throw new Error("Add at least one spool to this AMS group.");
    }
    const now = new Date().toISOString();
    const group: AmsGroup = {
        id: existing?.id ?? createId(),
        name: cleanName,
        spoolIds: cleanSpoolIds,
        notes: input.notes?.trim() || undefined,
        createdAt: existing?.createdAt ?? now,
        updatedAt: now,
    };
    await db.amsGroups.put(group);
    return group;
};

export const deleteAmsGroup = async (groupId: string): Promise<void> => {
    await db.amsGroups.delete(groupId);
};
