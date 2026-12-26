import { afterEach, describe, expect, it } from "vitest";

import { db } from "../db";
import type { FilamentBackup } from "../types";
import { createBackup, parseBackup, replaceWithBackup } from "./backup";

const validBackup: FilamentBackup = {
    app: "spoolbook",
    version: 1,
    exportedAt: "2026-07-20T10:00:00.000Z",
    spools: [
        {
            id: "spool-1",
            name: "PETG Black",
            initialWeightG: 1000,
            material: "PETG",
            createdAt: "2026-07-20T10:00:00.000Z",
            updatedAt: "2026-07-20T10:00:00.000Z",
        },
    ],
    prints: [
        {
            id: "print-1",
            spoolId: "spool-1",
            projectName: "Bracket",
            quantity: 2,
            gramsPerItem: 13,
            printedAt: "2026-07-20T11:00:00.000Z",
            createdAt: "2026-07-20T11:00:00.000Z",
            updatedAt: "2026-07-20T11:00:00.000Z",
        },
    ],
    adjustments: [],
};

afterEach(async () => {
    await db.transaction(
        "rw",
        db.spools,
        db.prints,
        db.adjustments,
        async () => {
            await Promise.all([
                db.spools.clear(),
                db.prints.clear(),
                db.adjustments.clear(),
            ]);
        },
    );
});

describe("backup validation and persistence", () => {
    it("parses a valid versioned backup", () => {
        expect(parseBackup(JSON.stringify(validBackup))).toEqual(validBackup);
    });

    it("rejects malformed JSON and orphaned history", () => {
        expect(() => parseBackup("{")).toThrow("not valid JSON");
        expect(() =>
            parseBackup(
                JSON.stringify({
                    ...validBackup,
                    prints: [
                        { ...validBackup.prints[0], spoolId: "missing-spool" },
                    ],
                }),
            ),
        ).toThrow("missing spool");
    });

    it("rejects duplicate record IDs", () => {
        expect(() =>
            parseBackup(
                JSON.stringify({
                    ...validBackup,
                    prints: [validBackup.prints[0], validBackup.prints[0]],
                }),
            ),
        ).toThrow("The print history contains duplicate IDs.");
        expect(() =>
            parseBackup(
                JSON.stringify({
                    ...validBackup,
                    spools: [validBackup.spools[0], validBackup.spools[0]],
                }),
            ),
        ).toThrow("The spool list contains duplicate IDs.");
    });

    it("rejects invalid fields without exposing validation-library details", () => {
        expect(() =>
            parseBackup(JSON.stringify({ ...validBackup, exportedAt: 123 })),
        ).toThrow("This file isn't a valid Spoolbook backup.");
        expect(() =>
            parseBackup(
                JSON.stringify({
                    ...validBackup,
                    spools: [{ ...validBackup.spools[0], name: "" }],
                }),
            ),
        ).toThrow("This file isn't a valid Spoolbook backup.");
    });

    it("atomically replaces and exports IndexedDB data", async () => {
        await replaceWithBackup(validBackup);
        const exported = await createBackup();
        expect(exported.spools).toEqual(validBackup.spools);
        expect(exported.prints).toEqual(validBackup.prints);
        expect(exported.adjustments).toEqual([]);
    });

    it("supports expanded materials and legacy currency fields on import while omitting currency on export", async () => {
        const legacyWithExpandedMaterial = {
            ...validBackup,
            spools: [
                {
                    ...validBackup.spools[0],
                    material: "PLA-CF" as const,
                    purchasePrice: 185,
                    purchaseCurrency: "HKD",
                },
            ],
        };
        const parsed = parseBackup(JSON.stringify(legacyWithExpandedMaterial));
        expect(parsed.spools[0].material).toBe("PLA-CF");
        expect(parsed.spools[0].purchasePrice).toBe(185);

        await replaceWithBackup(parsed);
        const exported = await createBackup();
        expect(exported.spools[0].purchasePrice).toBe(185);
        expect(exported.spools[0].purchaseCurrency).toBeUndefined();
    });

    it("round-trips AMS groups and linked AMS print IDs in backups", async () => {
        const withAms: FilamentBackup = {
            ...validBackup,
            prints: [{ ...validBackup.prints[0], amsPrintId: "ams-batch-1" }],
            amsGroups: [
                {
                    id: "group-1",
                    name: "AMS 1",
                    spoolIds: ["spool-1"],
                    notes: "Main unit",
                    createdAt: "2026-07-20T10:00:00.000Z",
                    updatedAt: "2026-07-20T10:00:00.000Z",
                },
            ],
        };
        const parsed = parseBackup(JSON.stringify(withAms));
        await replaceWithBackup(parsed);
        const exported = await createBackup();
        expect(exported.prints[0].amsPrintId).toBe("ams-batch-1");
        expect(exported.amsGroups).toEqual(withAms.amsGroups);
    });
});
