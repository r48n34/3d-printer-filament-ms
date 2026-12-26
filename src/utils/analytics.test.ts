import { describe, expect, it } from "vitest";

import type { PrintRecord, Spool } from "../types";
import { computeInventoryAnalytics } from "./analytics";

const now = new Date("2026-12-20T12:00:00.000Z");

const spools: Spool[] = [
    {
        id: "s1",
        name: "Matte Black PLA",
        initialWeightG: 1000,
        material: "PLA Matte",
        brand: "Bambu Lab",
        purchaseDate: "2026-12-01",
        purchasePrice: 150,
        createdAt: "2026-12-01T00:00:00.000Z",
        updatedAt: "2026-12-01T00:00:00.000Z",
    },
    {
        id: "s2",
        name: "Clear PETG",
        initialWeightG: 500,
        material: "PETG",
        brand: "eSun",
        purchaseDate: "2026-08-10",
        purchasePrice: 100,
        createdAt: "2026-08-10T00:00:00.000Z",
        updatedAt: "2026-08-10T00:00:00.000Z",
    },
    {
        id: "s3",
        name: "Mystery TPU",
        initialWeightG: 500,
        material: "TPU",
        createdAt: "2026-11-01T00:00:00.000Z",
        updatedAt: "2026-11-01T00:00:00.000Z",
    },
];

const prints: PrintRecord[] = [
    {
        id: "p1",
        spoolId: "s1",
        projectName: "Desk Tray",
        quantity: 2,
        gramsPerItem: 50,
        printedAt: "2026-12-10T09:00:00.000Z",
        createdAt: "2026-12-10T09:00:00.000Z",
        updatedAt: "2026-12-10T09:00:00.000Z",
    },
    {
        id: "p2",
        spoolId: "s2",
        projectName: "Desk Tray",
        quantity: 1,
        gramsPerItem: 100,
        printedAt: "2026-09-15T09:00:00.000Z",
        createdAt: "2026-09-15T09:00:00.000Z",
        updatedAt: "2026-09-15T09:00:00.000Z",
    },
    {
        id: "p3",
        spoolId: "s3",
        projectName: "Bumper",
        quantity: 4,
        gramsPerItem: 10,
        printedAt: "2026-12-15T09:00:00.000Z",
        createdAt: "2026-12-15T09:00:00.000Z",
        updatedAt: "2026-12-15T09:00:00.000Z",
    },
];

describe("computeInventoryAnalytics", () => {
    it("computes usage, cost, inventory spend, and breakdowns for all time", () => {
        const result = computeInventoryAnalytics(
            spools,
            prints,
            [],
            "all",
            now,
        );

        expect(result.totalUsedG).toBe(240);
        expect(result.printCount).toBe(3);
        expect(result.totalItemsPrinted).toBe(7);
        expect(result.avgGramsPerPrint).toBe(80);
        expect(result.estimatedPrintCost).toBe(35);
        expect(result.pricedPrintCount).toBe(2);
        expect(result.unpricedPrintCount).toBe(1);
        expect(result.totalInventorySpend).toBe(250);
        expect(result.pricedSpoolCount).toBe(2);
        expect(result.avgPricePerKg).toBe(166.67);
        expect(result.activeSpoolCount).toBe(3);
        expect(result.totalRemainingG).toBe(1760);

        expect(result.monthly.map((m) => m.monthKey)).toEqual([
            "2026-09",
            "2026-12",
        ]);
        expect(result.materials[0].material).toBe("PLA Matte");
        expect(result.materials[0].avgPricePerKg).toBe(150);
        expect(result.materials[1].material).toBe("PETG");
        expect(result.materials[1].avgPricePerKg).toBe(200);
        expect(result.brands.map((b) => b.brand)).toEqual([
            "Bambu Lab",
            "eSun",
            "Unbranded",
        ]);
        expect(result.topProjects[0]).toMatchObject({
            projectName: "Desk Tray",
            printCount: 2,
            itemCount: 3,
            usedG: 200,
            estimatedCost: 35,
            hasPricedPrints: true,
        });
    });

    it("filters prints and spend by time range", () => {
        const result = computeInventoryAnalytics(
            spools,
            prints,
            [],
            "30d",
            now,
        );

        expect(result.totalUsedG).toBe(140);
        expect(result.printCount).toBe(2);
        expect(result.estimatedPrintCost).toBe(15);
        expect(result.totalInventorySpend).toBe(150);
        expect(result.pricedSpoolCount).toBe(1);
    });

    it("counts a multi-spool AMS print as a single print run while summing all spool weights and costs", () => {
        const amsPrints: PrintRecord[] = [
            {
                id: "ams-r1",
                spoolId: "s1",
                amsPrintId: "batch-1",
                projectName: "Color Sign",
                quantity: 2,
                gramsPerItem: 25,
                printedAt: "2026-12-18T10:00:00.000Z",
                createdAt: "2026-12-18T10:00:00.000Z",
                updatedAt: "2026-12-18T10:00:00.000Z",
            },
            {
                id: "ams-r2",
                spoolId: "s2",
                amsPrintId: "batch-1",
                projectName: "Color Sign",
                quantity: 2,
                gramsPerItem: 15,
                printedAt: "2026-12-18T10:00:00.000Z",
                createdAt: "2026-12-18T10:00:00.000Z",
                updatedAt: "2026-12-18T10:00:00.000Z",
            },
        ];
        const result = computeInventoryAnalytics(
            spools,
            amsPrints,
            [],
            "all",
            now,
        );
        expect(result.printCount).toBe(1);
        expect(result.totalItemsPrinted).toBe(2);
        expect(result.totalUsedG).toBe(80);
        expect(result.estimatedPrintCost).toBe(13.5);
        expect(result.topProjects[0]).toMatchObject({
            projectName: "Color Sign",
            printCount: 1,
            itemCount: 2,
            usedG: 80,
        });
    });
});
