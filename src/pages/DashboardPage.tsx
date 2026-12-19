import { Button, Skeleton } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import { IconArrowUpRight, IconPlus } from "@tabler/icons-react";
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";

import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { QuickPrintSection } from "../components/QuickPrintSection";
import { SpoolCard } from "../components/SpoolCard";
import { SpoolFormModal } from "../components/SpoolFormModal";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import type { Spool } from "../types";
import {
    formatStockPercent,
    getProgressValue,
    getStockPercent,
} from "../utils/filament";
import { formatGrams } from "../utils/format";

export function DashboardPage() {
    const { spools, prints, adjustments, balanceBySpool, loading } =
        useInventoryData();
    const activeSpools = spools.filter((spool) => !spool.archivedAt);
    const archivedCount = spools.length - activeSpools.length;
    const totalRemaining = activeSpools.reduce(
        (sum, spool) => sum + (balanceBySpool.get(spool.id) ?? 0),
        0,
    );
    const totalInitial = activeSpools.reduce(
        (sum, spool) => sum + spool.initialWeightG,
        0,
    );
    const negativeCount = activeSpools.filter(
        (spool) => (balanceBySpool.get(spool.id) ?? 0) < 0,
    ).length;
    const stockPercent = getProgressValue(totalRemaining, totalInitial);
    const stockPercentLabel = formatStockPercent(
        getStockPercent(totalRemaining, totalInitial),
    );
    const totalIsNegative = totalRemaining < 0;
    const hasArchivedOnly =
        !loading && activeSpools.length === 0 && archivedCount > 0;
    const [spoolOpened, spoolModal] = useDisclosure(false);
    const [editingSpool, setEditingSpool] = useState<Spool>();
    const navigate = useNavigate();
    const totalParts = formatGrams(totalRemaining).split(" ");
    const totalUnit = totalParts.pop();
    const totalValue = totalParts.join(" ");
    const stockStatusLabel = totalIsNegative
        ? "Balance below zero"
        : negativeCount > 0
          ? "Review spool balances"
          : hasArchivedOnly
            ? "Only archived spools"
            : "Live stock";
    const stockNote = loading
        ? "Reading your local shelf…"
        : !activeSpools.length
          ? archivedCount
              ? `No active spools. ${archivedCount} archived ${archivedCount === 1 ? "spool remains" : "spools remain"} in your library.`
              : "Your shelf is empty. Add a spool to start tracking."
          : totalIsNegative
            ? `Active balances total ${formatGrams(totalRemaining)} — below zero. Review recent prints or adjust stock.`
            : negativeCount > 0
              ? `${negativeCount} active ${negativeCount === 1 ? "spool is" : "spools are"} below zero. Review recorded usage or adjust stock.`
              : `Across ${activeSpools.length} active ${activeSpools.length === 1 ? "spool" : "spools"}, ready for the next idea.`;
    const stockDialLabel = loading
        ? "Loading filament stock summary"
        : !activeSpools.length
          ? "No active spools to summarize"
          : totalIsNegative
            ? `Active spool balances total ${formatGrams(totalRemaining)}, below zero`
            : `Active spool balances are ${stockPercentLabel} of their starting weight`;

    const openCreateSpool = () => {
        setEditingSpool(undefined);
        spoolModal.open();
    };

    const openEditSpool = (spool: Spool) => {
        setEditingSpool(spool);
        spoolModal.open();
    };

    const toggleArchive = (spool: Spool) => {
        const restoring = Boolean(spool.archivedAt);
        modals.openConfirmModal({
            title: restoring ? "Restore this spool?" : "Archive this spool?",
            children: restoring
                ? `${spool.name} will be available for new print records again.`
                : `New prints will be disabled, but all data and history for ${spool.name} will remain available.`,
            labels: {
                confirm: restoring ? "Restore spool" : "Archive spool",
                cancel: "Cancel",
            },
            onConfirm: async () => {
                await db.spools.update(spool.id, {
                    archivedAt: restoring
                        ? undefined
                        : new Date().toISOString(),
                    updatedAt: new Date().toISOString(),
                });
                notifications.show({
                    color: "teal",
                    message: `${spool.name} ${restoring ? "restored" : "archived"}.`,
                });
            },
        });
    };

    return (
        <div className="page-stack dashboard-page">
            <PageHeader
                title="Workshop overview"
                description="Every spool, every print, every gram, right where you left it."
                actions={
                    <Button
                        leftSection={<IconPlus size={18} />}
                        onClick={openCreateSpool}
                    >
                        Add spool
                    </Button>
                }
            />

            <div className="overview-grid">
                <section
                    className={`stock-hero${totalIsNegative ? " stock-hero--danger" : negativeCount > 0 ? " stock-hero--warning" : ""}${hasArchivedOnly ? " stock-hero--archived" : ""}`}
                    aria-labelledby="stock-title"
                >
                    <div className="stock-hero-head">
                        <p className="stock-label" id="stock-title">
                            Filament on hand
                        </p>
                        <p
                            className={`stock-state${totalIsNegative ? " is-danger" : negativeCount > 0 ? " is-warning" : ""}${hasArchivedOnly ? " is-muted" : ""}`}
                        >
                            <span aria-hidden="true" />
                            {stockStatusLabel}
                        </p>
                    </div>
                    <div className="stock-hero-value">
                        <div className="stock-total">
                            <strong>{loading ? "—" : totalValue}</strong>
                            <span>{loading ? "" : totalUnit}</span>
                        </div>
                        <p className="stock-note">{stockNote}</p>
                    </div>
                    <div className="stock-meter">
                        <div
                            className="stock-progress"
                            role="progressbar"
                            aria-label="Active spool stock remaining"
                            aria-valuemin={0}
                            aria-valuemax={100}
                            aria-valuenow={Math.round(stockPercent)}
                            aria-valuetext={stockDialLabel}
                        >
                            <span
                                style={{
                                    width: loading
                                        ? "0%"
                                        : `${stockPercent}%`,
                                }}
                            />
                        </div>
                        <div className="stock-meter-copy">
                            <strong>
                                {loading
                                    ? "Reading local shelf"
                                    : `${stockPercentLabel} of starting stock`}
                            </strong>
                            <span>
                                {activeSpools.length} active{" "}
                                {activeSpools.length === 1 ? "spool" : "spools"}
                            </span>
                        </div>
                    </div>
                    <div className="stock-hero-foot">
                        <span>Started with {formatGrams(totalInitial)}</span>
                        <span>
                            {archivedCount} archived{" "}
                            {archivedCount === 1 ? "spool" : "spools"}
                        </span>
                    </div>
                </section>

                {loading ? (
                    <section
                        className="quick-print-section quick-print-loading"
                        aria-label="Loading quick print form"
                    >
                        <Skeleton height={42} width="55%" radius="lg" />
                        <Skeleton height={70} radius="lg" mt="lg" />
                        <Skeleton height={70} radius="lg" mt="md" />
                        <Skeleton height={90} radius="lg" mt="md" />
                        <Skeleton height={44} radius="lg" mt="md" />
                    </section>
                ) : (
                    <QuickPrintSection
                        spools={spools}
                        prints={prints}
                        adjustments={adjustments}
                        onAddSpool={openCreateSpool}
                    />
                )}
            </div>

            {loading ? (
                <section className="shelf-section">
                    <div className="section-heading">
                        <div>
                            <h2>On the shelf</h2>
                            <p>Gathering your spools…</p>
                        </div>
                    </div>
                    <div className="spool-grid">
                        {Array.from({ length: 3 }, (_, index) => (
                            <Skeleton key={index} height={260} radius={26} />
                        ))}
                    </div>
                </section>
            ) : activeSpools.length ? (
                <section className="shelf-section">
                    <div className="section-heading">
                        <div>
                            <h2>On the shelf</h2>
                            <p>
                                {activeSpools.length} active{" "}
                                {activeSpools.length === 1 ? "spool" : "spools"}{" "}
                                in your rotation
                            </p>
                        </div>
                        <Link to="/filaments" className="text-link">
                            View all spools
                            <IconArrowUpRight size={16} />
                        </Link>
                    </div>
                    <div className="spool-grid">
                        {activeSpools.slice(0, 6).map((spool) => (
                            <SpoolCard
                                key={spool.id}
                                spool={spool}
                                balance={balanceBySpool.get(spool.id) ?? 0}
                                onEdit={() => openEditSpool(spool)}
                                onArchive={() => toggleArchive(spool)}
                                onOpen={() =>
                                    navigate(`/filaments/${spool.id}`)
                                }
                            />
                        ))}
                    </div>
                </section>
            ) : (
                <section className="shelf-section">
                    <div className="section-heading">
                        <div>
                            <h2>On the shelf</h2>
                            <p>Your active filament collection</p>
                        </div>
                    </div>
                    <EmptyState
                        title={
                            archivedCount
                                ? "No active spools on the shelf"
                                : "Your shelf is ready for its first spool"
                        }
                        description={
                            archivedCount
                                ? `${archivedCount} archived ${archivedCount === 1 ? "spool remains" : "spools remain"} in your library. Add a new spool, or restore an archived one to start printing again.`
                                : "Add a filament spool to see its balance, log prints, and keep your material costs in view."
                        }
                        actionLabel="Add filament spool"
                        onAction={openCreateSpool}
                    />
                </section>
            )}

            <SpoolFormModal
                opened={spoolOpened}
                onClose={spoolModal.close}
                spool={editingSpool}
            />
        </div>
    );
}
