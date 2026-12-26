import { SegmentedControl, Skeleton } from "@mantine/core";
import {
    IconChartBar,
    IconCoin,
    IconDisc,
    IconPrinter,
    IconScale,
} from "@tabler/icons-react";
import { useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";

import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { SpoolSwatch } from "../components/SpoolSwatch";
import { useInventoryData } from "../hooks/useInventoryData";
import {
    type AnalyticsRange,
    computeInventoryAnalytics,
} from "../utils/analytics";
import { formatStockPercent, getMaterialName } from "../utils/filament";
import { formatGrams, formatPrice } from "../utils/format";

type TrendMetric = "usage" | "cost";

const RANGE_OPTIONS: Array<{ label: string; value: AnalyticsRange }> = [
    { label: "30D", value: "30d" },
    { label: "90D", value: "90d" },
    { label: "1Y", value: "1y" },
    { label: "All", value: "all" },
];

export function AnalysisPage() {
    const navigate = useNavigate();
    const { spools, prints, adjustments, loading } = useInventoryData();
    const [range, setRange] = useState<AnalyticsRange>("all");
    const [trendMetric, setTrendMetric] = useState<TrendMetric>("usage");

    const analytics = useMemo(
        () => computeInventoryAnalytics(spools, prints, adjustments, range),
        [spools, prints, adjustments, range],
    );

    const maxMonthlyValue = useMemo(() => {
        const values = analytics.monthly.map((month) =>
            trendMetric === "usage" ? month.usedG : month.cost,
        );
        return Math.max(...values, 0);
    }, [analytics.monthly, trendMetric]);

    return (
        <div className="page-stack analysis-page">
            <PageHeader
                title="Analysis"
                description="Filament usage, pricing, and inventory trends."
                actions={
                    !loading && spools.length > 0 ? (
                        <SegmentedControl
                            aria-label="Analysis time range"
                            value={range}
                            onChange={(value) =>
                                setRange(value as AnalyticsRange)
                            }
                            data={RANGE_OPTIONS}
                        />
                    ) : undefined
                }
            />

            {loading ? (
                <div
                    className="analysis-skeleton"
                    aria-label="Loading analysis"
                >
                    <div className="analysis-kpi-grid">
                        <Skeleton height={116} radius={14} />
                        <Skeleton height={116} radius={14} />
                        <Skeleton height={116} radius={14} />
                        <Skeleton height={116} radius={14} />
                    </div>
                    <Skeleton height={240} radius={14} />
                </div>
            ) : spools.length === 0 ? (
                <EmptyState
                    title="No data to analyze yet"
                    description="Add spools and log prints to see usage, spending, and material breakdowns."
                    actionLabel="Go to filaments"
                    onAction={() => navigate("/filaments")}
                />
            ) : (
                <>
                    <section
                        className="analysis-kpi-grid"
                        aria-label="Key metrics"
                    >
                        <article className="panel kpi-card">
                            <div className="kpi-head">
                                <span>Filament used</span>
                                <IconPrinter size={18} aria-hidden="true" />
                            </div>
                            <strong className="kpi-value">
                                {formatGrams(analytics.totalUsedG)}
                            </strong>
                            <p className="kpi-sub">
                                {analytics.printCount}{" "}
                                {analytics.printCount === 1
                                    ? "print"
                                    : "prints"}{" "}
                                · {analytics.totalItemsPrinted}{" "}
                                {analytics.totalItemsPrinted === 1
                                    ? "item"
                                    : "items"}
                            </p>
                        </article>

                        <article className="panel kpi-card">
                            <div className="kpi-head">
                                <span>Estimated print cost</span>
                                <IconCoin size={18} aria-hidden="true" />
                            </div>
                            <strong className="kpi-value">
                                {analytics.pricedPrintCount > 0
                                    ? formatPrice(analytics.estimatedPrintCost)
                                    : "Not priced"}
                            </strong>
                            <p className="kpi-sub">
                                {analytics.pricedPrintCount > 0
                                    ? analytics.unpricedPrintCount > 0
                                        ? `${analytics.pricedPrintCount} priced · ${analytics.unpricedPrintCount} unpriced`
                                        : `Avg ${formatPrice(analytics.estimatedPrintCost / analytics.pricedPrintCount)} per print`
                                    : "Add purchase prices to estimate print cost"}
                            </p>
                        </article>

                        <article className="panel kpi-card">
                            <div className="kpi-head">
                                <span>Inventory spend</span>
                                <IconChartBar size={18} aria-hidden="true" />
                            </div>
                            <strong className="kpi-value">
                                {analytics.pricedSpoolCount > 0
                                    ? formatPrice(analytics.totalInventorySpend)
                                    : "Not priced"}
                            </strong>
                            <p className="kpi-sub">
                                {analytics.avgPricePerKg !== undefined
                                    ? `${formatPrice(analytics.avgPricePerKg)} avg per kg (${analytics.pricedSpoolCount} ${analytics.pricedSpoolCount === 1 ? "spool" : "spools"})`
                                    : "No priced spools in this range"}
                            </p>
                        </article>

                        <article className="panel kpi-card">
                            <div className="kpi-head">
                                <span>Active stock remaining</span>
                                <IconScale size={18} aria-hidden="true" />
                            </div>
                            <strong className="kpi-value">
                                {formatGrams(analytics.totalRemainingG)}
                            </strong>
                            <p className="kpi-sub">
                                {analytics.activeSpoolCount} active
                                {analytics.lowStockCount > 0
                                    ? ` · ${analytics.lowStockCount} low`
                                    : ""}
                                {analytics.belowZeroCount > 0
                                    ? ` · ${analytics.belowZeroCount} below zero`
                                    : ""}
                                {analytics.archivedSpoolCount > 0
                                    ? ` · ${analytics.archivedSpoolCount} archived`
                                    : ""}
                            </p>
                        </article>
                    </section>

                    <section
                        className="panel analysis-section"
                        aria-labelledby="analysis-monthly-heading"
                    >
                        <div className="analysis-section-head">
                            <div>
                                <h2 id="analysis-monthly-heading">
                                    Monthly activity
                                </h2>
                                <p>
                                    {analytics.printCount > 0
                                        ? `Average ${formatGrams(analytics.avgGramsPerPrint)} per print`
                                        : "No prints recorded in this period"}
                                </p>
                            </div>
                            {analytics.monthly.length > 0 ? (
                                <SegmentedControl
                                    size="xs"
                                    aria-label="Monthly chart metric"
                                    value={trendMetric}
                                    onChange={(value) =>
                                        setTrendMetric(value as TrendMetric)
                                    }
                                    data={[
                                        { label: "Usage (g)", value: "usage" },
                                        { label: "Cost", value: "cost" },
                                    ]}
                                />
                            ) : null}
                        </div>

                        {analytics.monthly.length > 0 ? (
                            <div
                                className="monthly-chart"
                                role="list"
                                aria-label="Monthly usage and cost"
                            >
                                {analytics.monthly.map((month) => {
                                    const raw =
                                        trendMetric === "usage"
                                            ? month.usedG
                                            : month.cost;
                                    const pct =
                                        maxMonthlyValue > 0
                                            ? Math.max(
                                                  raw > 0 ? 4 : 0,
                                                  (raw / maxMonthlyValue) * 100,
                                              )
                                            : 0;
                                    return (
                                        <div
                                            key={month.monthKey}
                                            className="monthly-col"
                                            role="listitem"
                                        >
                                            <span className="monthly-value">
                                                {trendMetric === "usage"
                                                    ? formatGrams(month.usedG)
                                                    : formatPrice(month.cost)}
                                            </span>
                                            <div className="monthly-track">
                                                <div
                                                    className="monthly-bar"
                                                    style={{
                                                        height: `${pct}%`,
                                                    }}
                                                />
                                            </div>
                                            <span className="monthly-label">
                                                {month.label}
                                            </span>
                                        </div>
                                    );
                                })}
                            </div>
                        ) : (
                            <p className="analysis-empty-inline">
                                Log prints to see monthly usage and cost trends.
                            </p>
                        )}
                    </section>

                    <div className="analysis-two-col">
                        <section
                            className="panel analysis-section"
                            aria-labelledby="analysis-materials-heading"
                        >
                            <div className="analysis-section-head">
                                <div>
                                    <h2 id="analysis-materials-heading">
                                        By material
                                    </h2>
                                    <p>
                                        Usage, remaining stock, and average
                                        price per kg
                                    </p>
                                </div>
                            </div>

                            <ul className="breakdown-list">
                                {analytics.materials.map((item) => (
                                    <li
                                        key={item.material}
                                        className="breakdown-item"
                                    >
                                        <div className="breakdown-top">
                                            <div>
                                                <strong>{item.material}</strong>
                                                <span>
                                                    {item.spoolCount}{" "}
                                                    {item.spoolCount === 1
                                                        ? "spool"
                                                        : "spools"}
                                                    {item.avgPricePerKg !==
                                                    undefined
                                                        ? ` · ${formatPrice(item.avgPricePerKg)} / kg`
                                                        : ""}
                                                </span>
                                            </div>
                                            <div className="breakdown-right">
                                                <strong>
                                                    {formatGrams(item.usedG)}{" "}
                                                    used
                                                </strong>
                                                <span>
                                                    {formatGrams(
                                                        item.remainingG,
                                                    )}{" "}
                                                    left
                                                    {item.totalSpend > 0
                                                        ? ` · spend ${formatPrice(item.totalSpend)}`
                                                        : ""}
                                                </span>
                                            </div>
                                        </div>
                                        <div
                                            className="breakdown-bar"
                                            aria-hidden="true"
                                        >
                                            <span
                                                style={{
                                                    width: `${Math.min(100, item.usageSharePercent)}%`,
                                                }}
                                            />
                                        </div>
                                    </li>
                                ))}
                            </ul>
                        </section>

                        <section
                            className="panel analysis-section"
                            aria-labelledby="analysis-brands-heading"
                        >
                            <div className="analysis-section-head">
                                <div>
                                    <h2 id="analysis-brands-heading">
                                        By brand
                                    </h2>
                                    <p>
                                        Filament usage and purchase spend per
                                        brand
                                    </p>
                                </div>
                            </div>

                            <ul className="breakdown-list">
                                {analytics.brands.map((item) => (
                                    <li
                                        key={item.brand}
                                        className="breakdown-item"
                                    >
                                        <div className="breakdown-top">
                                            <div>
                                                <strong>{item.brand}</strong>
                                                <span>
                                                    {item.spoolCount}{" "}
                                                    {item.spoolCount === 1
                                                        ? "spool"
                                                        : "spools"}
                                                </span>
                                            </div>
                                            <div className="breakdown-right">
                                                <strong>
                                                    {formatGrams(item.usedG)}{" "}
                                                    used
                                                </strong>
                                                <span>
                                                    {item.totalSpend > 0
                                                        ? `Spend ${formatPrice(item.totalSpend)}`
                                                        : "Not priced"}
                                                    {item.estimatedPrintCost > 0
                                                        ? ` · cost ${formatPrice(item.estimatedPrintCost)}`
                                                        : ""}
                                                </span>
                                            </div>
                                        </div>
                                        <div
                                            className="breakdown-bar"
                                            aria-hidden="true"
                                        >
                                            <span
                                                style={{
                                                    width: `${Math.min(100, item.usageSharePercent)}%`,
                                                }}
                                            />
                                        </div>
                                    </li>
                                ))}
                            </ul>
                        </section>
                    </div>

                    <div className="analysis-two-col">
                        <section
                            className="panel analysis-section"
                            aria-labelledby="analysis-spools-heading"
                        >
                            <div className="analysis-section-head">
                                <div>
                                    <h2 id="analysis-spools-heading">
                                        Top spools
                                    </h2>
                                    <p>
                                        Most used spools in the selected range
                                    </p>
                                </div>
                                <IconDisc size={18} aria-hidden="true" />
                            </div>

                            {analytics.topSpools.length > 0 ? (
                                <ul className="rank-list">
                                    {analytics.topSpools.map((item) => (
                                        <li
                                            key={item.spool.id}
                                            className="rank-item"
                                        >
                                            <SpoolSwatch
                                                size="small"
                                                color={item.spool.color}
                                            />
                                            <div className="rank-copy">
                                                <Link
                                                    to={`/filaments/${item.spool.id}`}
                                                    className="spool-link"
                                                >
                                                    {item.spool.name}
                                                </Link>
                                                <p>
                                                    {getMaterialName(
                                                        item.spool,
                                                    )}{" "}
                                                    · {item.printCount}{" "}
                                                    {item.printCount === 1
                                                        ? "print"
                                                        : "prints"}{" "}
                                                    ·{" "}
                                                    {formatStockPercent(
                                                        item.stockPercent,
                                                    )}{" "}
                                                    left
                                                </p>
                                            </div>
                                            <div className="rank-right">
                                                <strong>
                                                    {formatGrams(item.usedG)}
                                                </strong>
                                                <span>
                                                    {item.estimatedCost !==
                                                    undefined
                                                        ? formatPrice(
                                                              item.estimatedCost,
                                                          )
                                                        : "Not priced"}
                                                </span>
                                            </div>
                                        </li>
                                    ))}
                                </ul>
                            ) : (
                                <p className="analysis-empty-inline">
                                    No spool usage recorded in this period.
                                </p>
                            )}
                        </section>

                        <section
                            className="panel analysis-section"
                            aria-labelledby="analysis-projects-heading"
                        >
                            <div className="analysis-section-head">
                                <div>
                                    <h2 id="analysis-projects-heading">
                                        Top projects
                                    </h2>
                                    <p>
                                        Highest filament usage by project name
                                    </p>
                                </div>
                                <IconPrinter size={18} aria-hidden="true" />
                            </div>

                            {analytics.topProjects.length > 0 ? (
                                <ul className="rank-list">
                                    {analytics.topProjects.map((project) => (
                                        <li
                                            key={project.projectName}
                                            className="rank-item"
                                        >
                                            <div className="rank-copy">
                                                <strong>
                                                    {project.projectName}
                                                </strong>
                                                <p>
                                                    {project.printCount}{" "}
                                                    {project.printCount === 1
                                                        ? "run"
                                                        : "runs"}{" "}
                                                    · {project.itemCount}{" "}
                                                    {project.itemCount === 1
                                                        ? "item"
                                                        : "items"}
                                                </p>
                                            </div>
                                            <div className="rank-right">
                                                <strong>
                                                    {formatGrams(project.usedG)}
                                                </strong>
                                                <span>
                                                    {project.hasPricedPrints
                                                        ? formatPrice(
                                                              project.estimatedCost,
                                                          )
                                                        : "Not priced"}
                                                </span>
                                            </div>
                                        </li>
                                    ))}
                                </ul>
                            ) : (
                                <p className="analysis-empty-inline">
                                    No projects printed in this period.
                                </p>
                            )}
                        </section>
                    </div>
                </>
            )}
        </div>
    );
}
