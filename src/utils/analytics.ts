import dayjs from "dayjs";

import type { AdjustmentRecord, PrintRecord, Spool } from "../types";
import {
    calculateBalance,
    getEstimatedPrintCost,
    getMaterialName,
    getPrintTotal,
    getStockPercent,
} from "./filament";

export type AnalyticsRange = "30d" | "90d" | "1y" | "all";

export interface MonthlyMetric {
    monthKey: string;
    label: string;
    usedG: number;
    cost: number;
    printCount: number;
}

export interface MaterialBreakdown {
    material: string;
    spoolCount: number;
    usedG: number;
    usageSharePercent: number;
    remainingG: number;
    totalSpend: number;
    estimatedPrintCost: number;
    avgPricePerKg?: number;
}

export interface BrandBreakdown {
    brand: string;
    spoolCount: number;
    usedG: number;
    usageSharePercent: number;
    totalSpend: number;
    estimatedPrintCost: number;
}

export interface TopSpoolMetric {
    spool: Spool;
    usedG: number;
    printCount: number;
    estimatedCost?: number;
    remainingG: number;
    stockPercent: number;
}

export interface TopProjectMetric {
    projectName: string;
    printCount: number;
    itemCount: number;
    usedG: number;
    estimatedCost: number;
    hasPricedPrints: boolean;
}

export interface InventoryAnalytics {
    range: AnalyticsRange;
    totalUsedG: number;
    printCount: number;
    totalItemsPrinted: number;
    avgGramsPerPrint: number;
    estimatedPrintCost: number;
    pricedPrintCount: number;
    unpricedPrintCount: number;
    totalInventorySpend: number;
    pricedSpoolCount: number;
    avgPricePerKg?: number;
    activeSpoolCount: number;
    archivedSpoolCount: number;
    lowStockCount: number;
    belowZeroCount: number;
    totalRemainingG: number;
    totalStartingG: number;
    utilizationPercent: number;
    monthly: MonthlyMetric[];
    materials: MaterialBreakdown[];
    brands: BrandBreakdown[];
    topSpools: TopSpoolMetric[];
    topProjects: TopProjectMetric[];
}

const round2 = (value: number) => Math.round(value * 100) / 100;

export function getRangeStart(
    range: AnalyticsRange,
    now = new Date(),
): Date | undefined {
    const current = dayjs(now);
    switch (range) {
        case "30d":
            return current.subtract(30, "day").startOf("day").toDate();
        case "90d":
            return current.subtract(90, "day").startOf("day").toDate();
        case "1y":
            return current.subtract(1, "year").startOf("day").toDate();
        case "all":
            return undefined;
    }
}

export function computeInventoryAnalytics(
    spools: Spool[],
    prints: PrintRecord[],
    adjustments: AdjustmentRecord[],
    range: AnalyticsRange = "all",
    now = new Date(),
): InventoryAnalytics {
    const start = getRangeStart(range, now);
    const spoolsById = new Map(spools.map((spool) => [spool.id, spool]));
    const balanceBySpool = new Map<string, number>();

    for (const spool of spools) {
        balanceBySpool.set(
            spool.id,
            calculateBalance(
                spool,
                prints.filter((record) => record.spoolId === spool.id),
                adjustments.filter((record) => record.spoolId === spool.id),
            ),
        );
    }

    const filteredPrints = start
        ? prints.filter((record) => !dayjs(record.printedAt).isBefore(start))
        : prints;

    let totalUsedG = 0;
    let totalItemsPrinted = 0;
    let estimatedPrintCost = 0;
    let pricedPrintCount = 0;
    let unpricedPrintCount = 0;

    const seenRunKeys = new Set<string>();
    const seenMonthlyRuns = new Map<string, Set<string>>();
    const seenProjectRuns = new Map<string, Set<string>>();

    const monthlyMap = new Map<
        string,
        { label: string; usedG: number; cost: number; printCount: number }
    >();
    const spoolUsageMap = new Map<
        string,
        { usedG: number; printCount: number; cost: number; priced: boolean }
    >();
    const projectMap = new Map<
        string,
        {
            projectName: string;
            printCount: number;
            itemCount: number;
            usedG: number;
            cost: number;
            hasPricedPrints: boolean;
        }
    >();

    for (const print of filteredPrints) {
        const usedG = getPrintTotal(print);
        const spool = spoolsById.get(print.spoolId);
        const cost = spool ? getEstimatedPrintCost(spool, print) : undefined;
        const runKey = print.amsPrintId || print.id;
        const isNewRun = !seenRunKeys.has(runKey);
        if (isNewRun) {
            seenRunKeys.add(runKey);
            totalItemsPrinted += print.quantity;
        }

        totalUsedG += usedG;
        if (cost !== undefined) {
            estimatedPrintCost += cost;
            pricedPrintCount += 1;
        } else {
            unpricedPrintCount += 1;
        }

        const printedDay = dayjs(print.printedAt);
        const monthKey = printedDay.format("YYYY-MM");
        const existingMonth = monthlyMap.get(monthKey) ?? {
            label: printedDay.format("MMM YY"),
            usedG: 0,
            cost: 0,
            printCount: 0,
        };
        existingMonth.usedG += usedG;
        existingMonth.cost += cost ?? 0;
        const monthRuns = seenMonthlyRuns.get(monthKey) ?? new Set<string>();
        if (!monthRuns.has(runKey)) {
            monthRuns.add(runKey);
            seenMonthlyRuns.set(monthKey, monthRuns);
            existingMonth.printCount += 1;
        }
        monthlyMap.set(monthKey, existingMonth);

        const existingSpool = spoolUsageMap.get(print.spoolId) ?? {
            usedG: 0,
            printCount: 0,
            cost: 0,
            priced: false,
        };
        existingSpool.usedG += usedG;
        existingSpool.printCount += 1;
        if (cost !== undefined) {
            existingSpool.cost += cost;
            existingSpool.priced = true;
        }
        spoolUsageMap.set(print.spoolId, existingSpool);

        const projectKey = print.projectName.trim().toLowerCase();
        const existingProject = projectMap.get(projectKey) ?? {
            projectName: print.projectName.trim(),
            printCount: 0,
            itemCount: 0,
            usedG: 0,
            cost: 0,
            hasPricedPrints: false,
        };
        const projectRuns =
            seenProjectRuns.get(projectKey) ?? new Set<string>();
        if (!projectRuns.has(runKey)) {
            projectRuns.add(runKey);
            seenProjectRuns.set(projectKey, projectRuns);
            existingProject.printCount += 1;
            existingProject.itemCount += print.quantity;
        }
        existingProject.usedG += usedG;
        if (cost !== undefined) {
            existingProject.cost += cost;
            existingProject.hasPricedPrints = true;
        }
        projectMap.set(projectKey, existingProject);
    }

    const activeSpools = spools.filter((spool) => !spool.archivedAt);
    const archivedSpoolCount = spools.length - activeSpools.length;

    let totalRemainingG = 0;
    let totalStartingG = 0;
    let lowStockCount = 0;
    let belowZeroCount = 0;

    for (const spool of activeSpools) {
        const balance = balanceBySpool.get(spool.id) ?? spool.initialWeightG;
        totalRemainingG += balance;
        totalStartingG += spool.initialWeightG;
        if (balance < 0) {
            belowZeroCount += 1;
        } else if (getStockPercent(balance, spool.initialWeightG) < 20) {
            lowStockCount += 1;
        }
    }

    const spendSpools = start
        ? spools.filter((spool) => {
              const date = spool.purchaseDate ?? spool.createdAt;
              return !dayjs(date).isBefore(start);
          })
        : spools;

    let totalInventorySpend = 0;
    let pricedSpoolCount = 0;
    let pricedWeightG = 0;

    for (const spool of spendSpools) {
        if (spool.purchasePrice !== undefined) {
            totalInventorySpend += spool.purchasePrice;
            pricedSpoolCount += 1;
            pricedWeightG += spool.initialWeightG;
        }
    }

    const avgPricePerKg =
        pricedWeightG > 0
            ? round2((totalInventorySpend / pricedWeightG) * 1000)
            : undefined;

    const materialAcc = new Map<
        string,
        {
            spoolCount: number;
            usedG: number;
            remainingG: number;
            totalSpend: number;
            pricedWeightG: number;
            estimatedPrintCost: number;
        }
    >();
    const brandAcc = new Map<
        string,
        {
            brand: string;
            spoolCount: number;
            usedG: number;
            totalSpend: number;
            estimatedPrintCost: number;
        }
    >();

    for (const spool of spools) {
        const material = getMaterialName(spool);
        const usage = spoolUsageMap.get(spool.id);
        const balance = spool.archivedAt
            ? 0
            : (balanceBySpool.get(spool.id) ?? spool.initialWeightG);

        const mEntry = materialAcc.get(material) ?? {
            spoolCount: 0,
            usedG: 0,
            remainingG: 0,
            totalSpend: 0,
            pricedWeightG: 0,
            estimatedPrintCost: 0,
        };
        mEntry.spoolCount += 1;
        mEntry.usedG += usage?.usedG ?? 0;
        mEntry.remainingG += balance;
        if (spool.purchasePrice !== undefined) {
            mEntry.totalSpend += spool.purchasePrice;
            mEntry.pricedWeightG += spool.initialWeightG;
        }
        mEntry.estimatedPrintCost += usage?.cost ?? 0;
        materialAcc.set(material, mEntry);

        const rawBrand = spool.brand?.trim() || "Unbranded";
        const brandKey = rawBrand.toLowerCase();
        const bEntry = brandAcc.get(brandKey) ?? {
            brand: rawBrand,
            spoolCount: 0,
            usedG: 0,
            totalSpend: 0,
            estimatedPrintCost: 0,
        };
        bEntry.spoolCount += 1;
        bEntry.usedG += usage?.usedG ?? 0;
        if (spool.purchasePrice !== undefined) {
            bEntry.totalSpend += spool.purchasePrice;
        }
        bEntry.estimatedPrintCost += usage?.cost ?? 0;
        brandAcc.set(brandKey, bEntry);
    }

    const safeTotalUsed = totalUsedG > 0 ? totalUsedG : 0;

    const materials: MaterialBreakdown[] = [...materialAcc.entries()]
        .map(([material, data]) => ({
            material,
            spoolCount: data.spoolCount,
            usedG: round2(data.usedG),
            usageSharePercent:
                safeTotalUsed > 0
                    ? round2((data.usedG / safeTotalUsed) * 100)
                    : 0,
            remainingG: round2(data.remainingG),
            totalSpend: round2(data.totalSpend),
            estimatedPrintCost: round2(data.estimatedPrintCost),
            avgPricePerKg:
                data.pricedWeightG > 0
                    ? round2((data.totalSpend / data.pricedWeightG) * 1000)
                    : undefined,
        }))
        .sort(
            (a, b) =>
                b.usedG - a.usedG ||
                b.remainingG - a.remainingG ||
                a.material.localeCompare(b.material),
        );

    const brands: BrandBreakdown[] = [...brandAcc.values()]
        .map((data) => ({
            brand: data.brand,
            spoolCount: data.spoolCount,
            usedG: round2(data.usedG),
            usageSharePercent:
                safeTotalUsed > 0
                    ? round2((data.usedG / safeTotalUsed) * 100)
                    : 0,
            totalSpend: round2(data.totalSpend),
            estimatedPrintCost: round2(data.estimatedPrintCost),
        }))
        .sort(
            (a, b) =>
                b.usedG - a.usedG ||
                b.totalSpend - a.totalSpend ||
                a.brand.localeCompare(b.brand),
        );

    const monthly: MonthlyMetric[] = [...monthlyMap.entries()]
        .sort(([left], [right]) => left.localeCompare(right))
        .slice(-12)
        .map(([monthKey, data]) => ({
            monthKey,
            label: data.label,
            usedG: round2(data.usedG),
            cost: round2(data.cost),
            printCount: data.printCount,
        }));

    const topSpools: TopSpoolMetric[] = [...spoolUsageMap.entries()]
        .flatMap(([spoolId, data]): TopSpoolMetric[] => {
            const spool = spoolsById.get(spoolId);
            if (!spool) return [];
            const remainingG = balanceBySpool.get(spool.id) ?? 0;
            const entry: TopSpoolMetric = {
                spool,
                usedG: round2(data.usedG),
                printCount: data.printCount,
                remainingG: round2(remainingG),
                stockPercent: getStockPercent(remainingG, spool.initialWeightG),
                ...(data.priced ? { estimatedCost: round2(data.cost) } : {}),
            };
            return [entry];
        })
        .sort(
            (a, b) =>
                b.usedG - a.usedG || a.spool.name.localeCompare(b.spool.name),
        )
        .slice(0, 5);

    const topProjects: TopProjectMetric[] = [...projectMap.values()]
        .map((data) => ({
            projectName: data.projectName,
            printCount: data.printCount,
            itemCount: data.itemCount,
            usedG: round2(data.usedG),
            estimatedCost: round2(data.cost),
            hasPricedPrints: data.hasPricedPrints,
        }))
        .sort(
            (a, b) =>
                b.usedG - a.usedG || a.projectName.localeCompare(b.projectName),
        )
        .slice(0, 5);

    const printCount = seenRunKeys.size;
    const avgGramsPerPrint =
        printCount > 0 ? round2(totalUsedG / printCount) : 0;
    const utilizationPercent =
        totalStartingG > 0
            ? round2(
                  Math.max(
                      0,
                      Math.min(
                          100,
                          ((totalStartingG - totalRemainingG) /
                              totalStartingG) *
                              100,
                      ),
                  ),
              )
            : 0;

    return {
        range,
        totalUsedG: round2(totalUsedG),
        printCount,
        totalItemsPrinted,
        avgGramsPerPrint,
        estimatedPrintCost: round2(estimatedPrintCost),
        pricedPrintCount,
        unpricedPrintCount,
        totalInventorySpend: round2(totalInventorySpend),
        pricedSpoolCount,
        avgPricePerKg,
        activeSpoolCount: activeSpools.length,
        archivedSpoolCount,
        lowStockCount,
        belowZeroCount,
        totalRemainingG: round2(totalRemainingG),
        totalStartingG: round2(totalStartingG),
        utilizationPercent,
        monthly,
        materials,
        brands,
        topSpools,
        topProjects,
    };
}
