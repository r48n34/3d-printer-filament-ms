import { afterEach, describe, expect, it } from "vitest";

import { db } from "../db";
import {
    deleteAmsGroup,
    deleteAmsPrint,
    saveAmsGroup,
    saveAmsPrint,
} from "./printRecords";

afterEach(async () => {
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
        },
    );
});

describe("AMS groups and multi-spool prints", () => {
    it("creates, updates, and deletes flexible AMS groups", async () => {
        const created = await saveAmsGroup({
            name: "AMS 1",
            spoolIds: ["s1", "s2", "s3", "s4", "s5"],
            notes: "5-color extended setup",
        });
        expect(created.spoolIds).toEqual(["s1", "s2", "s3", "s4", "s5"]);

        const updated = await saveAmsGroup(
            {
                name: "AMS 1 Updated",
                spoolIds: ["s2", "s6"],
            },
            created,
        );
        expect(updated.id).toBe(created.id);
        expect(updated.spoolIds).toEqual(["s2", "s6"]);
        expect(await db.amsGroups.count()).toBe(1);

        await deleteAmsGroup(created.id);
        expect(await db.amsGroups.count()).toBe(0);
    });

    it("saves, flexibly edits (add/remove/swap spools), and deletes AMS prints atomically", async () => {
        const created = await saveAmsPrint({
            projectName: "Multi-color Badge",
            quantity: 2,
            printedAt: "2026-12-26T08:00:00.000Z",
            notes: "First run",
            spools: [
                { spoolId: "s1", gramsPerItem: 12 },
                { spoolId: "s2", gramsPerItem: 8.5 },
            ],
        });

        expect(created.records).toHaveLength(2);
        expect(
            created.records.every((r) => r.amsPrintId === created.amsPrintId),
        ).toBe(true);

        // Edit: keep s1 with updated weight, remove s2, add outside spool s9
        const keptRecord = created.records.find((r) => r.spoolId === "s1")!;
        const edited = await saveAmsPrint(
            {
                projectName: "Multi-color Badge v2",
                quantity: 3,
                printedAt: "2026-12-26T09:00:00.000Z",
                spools: [
                    {
                        recordId: keptRecord.id,
                        spoolId: "s1",
                        gramsPerItem: 15,
                    },
                    { spoolId: "s9", gramsPerItem: 6 },
                ],
            },
            created.amsPrintId,
        );

        expect(edited.amsPrintId).toBe(created.amsPrintId);
        expect(edited.records).toHaveLength(2);
        const allPrints = await db.prints.toArray();
        expect(allPrints).toHaveLength(2);
        expect(allPrints.map((p) => p.spoolId).sort()).toEqual(["s1", "s9"]);
        expect(allPrints.find((p) => p.spoolId === "s1")?.id).toBe(
            keptRecord.id,
        );

        await deleteAmsPrint(created.amsPrintId);
        expect(await db.prints.count()).toBe(0);
    });
});
