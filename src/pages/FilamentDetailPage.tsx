import { ActionIcon, Button, Menu, Skeleton, Tooltip } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconAdjustmentsHorizontal,
    IconArchive,
    IconArrowLeft,
    IconArrowUpRight,
    IconCalendar,
    IconCoin,
    IconDisc,
    IconDots,
    IconEdit,
    IconPalette,
    IconPrinter,
    IconRestore,
    IconScale,
    IconTrash,
} from "@tabler/icons-react";
import { useState } from "react";
import { Link, useParams } from "react-router-dom";

import { AdjustmentFormModal } from "../components/AdjustmentFormModal";
import { PageHeader } from "../components/PageHeader";
import { PrintFormModal } from "../components/PrintFormModal";
import { SpoolFormModal } from "../components/SpoolFormModal";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import type {
    AdjustmentRecord,
    LedgerEntry,
    PrintRecord,
    Spool,
} from "../types";
import {
    formatStockPercent,
    getEstimatedPrintCost,
    getLedgerEntries,
    getMaterialName,
    getPrintTotal,
    getProgressValue,
    getStockPercent,
} from "../utils/filament";
import {
    formatDate,
    formatDateTime,
    formatGrams,
    formatMoney,
} from "../utils/format";

export function FilamentDetailPage() {
    const { spoolId } = useParams();
    const { spools, prints, adjustments, balanceBySpool, loading } =
        useInventoryData();
    const spool = spools.find(({ id }) => id === spoolId);
    const [editOpened, editModal] = useDisclosure(false);
    const [printOpened, printModal] = useDisclosure(false);
    const [adjustmentOpened, adjustmentModal] = useDisclosure(false);
    const [editingPrint, setEditingPrint] = useState<PrintRecord>();
    const [editingAdjustment, setEditingAdjustment] =
        useState<AdjustmentRecord>();

    if (loading) {
        return (
            <div className="detail-page" aria-busy="true">
                <Skeleton height={20} width={140} radius="md" />
                <Skeleton height={68} width="52%" radius="lg" />
                <div className="detail-overview">
                    <Skeleton height={430} radius={28} />
                    <Skeleton height={430} radius={28} />
                </div>
                <Skeleton height={320} radius={28} />
            </div>
        );
    }

    if (!spool) {
        return (
            <div className="detail-page">
                <Link to="/filaments" className="back-link">
                    <IconArrowLeft size={16} aria-hidden="true" />
                    Filament library
                </Link>
                <div className="detail-missing" role="alert">
                    <span className="empty-state-icon" aria-hidden="true">
                        <IconDisc size={29} stroke={1.6} />
                    </span>
                    <h1>Filament not found</h1>
                    <p>
                        This spool may have been removed or the link is no
                        longer valid.
                    </p>
                    <Button component={Link} to="/filaments">
                        Back to filaments
                    </Button>
                </div>
            </div>
        );
    }

    const spoolPrints = prints.filter((record) => record.spoolId === spool.id);
    const spoolAdjustments = adjustments.filter(
        (record) => record.spoolId === spool.id,
    );
    const entries = getLedgerEntries(spoolPrints, spoolAdjustments).reverse();
    const balance = balanceBySpool.get(spool.id) ?? spool.initialWeightG;
    const printedWeight = spoolPrints.reduce(
        (sum, record) => sum + getPrintTotal(record),
        0,
    );
    const estimatedCost =
        spool.purchasePrice === undefined
            ? undefined
            : spoolPrints.reduce(
                  (sum, record) =>
                      sum + (getEstimatedPrintCost(spool, record) ?? 0),
                  0,
              );
    const progress = getProgressValue(balance, spool.initialWeightG);
    const balancePercent = getStockPercent(balance, spool.initialWeightG);
    const percentLabel = formatStockPercent(balancePercent);
    const balanceParts = formatGrams(balance).split(" ");
    const unit = balanceParts.pop();
    const amount = balanceParts.join(" ");
    const isBelowZero = balance < 0;
    const isAboveStart = balance > spool.initialWeightG;
    const isLow = !isBelowZero && progress < 20;
    const stockLabel = spool.archivedAt
        ? "Archived spool"
        : isBelowZero
          ? "Below zero"
          : isLow
            ? "Running low"
            : "In stock";
    const balanceNote = isBelowZero
        ? `${percentLabel} of the ${formatGrams(spool.initialWeightG)} starting weight. The recorded balance is below zero.`
        : isAboveStart
          ? `${percentLabel} of the ${formatGrams(spool.initialWeightG)} starting weight on hand — more than the original starting weight.`
          : `${percentLabel} of the ${formatGrams(spool.initialWeightG)} starting weight left.`;
    const openPrint = (record?: PrintRecord) => {
        setEditingPrint(record);
        printModal.open();
    };

    const openAdjustment = (record?: AdjustmentRecord) => {
        setEditingAdjustment(record);
        adjustmentModal.open();
    };

    const toggleArchive = () => {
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

    const removeEntry = (entry: LedgerEntry) => {
        const label =
            entry.type === "print"
                ? entry.record.projectName
                : entry.record.reason;
        modals.openConfirmModal({
            title: "Delete this activity?",
            children: `“${label}” will be removed and this spool's balance will be recalculated.`,
            labels: { confirm: "Delete activity", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                if (entry.type === "print")
                    await db.prints.delete(entry.record.id);
                else await db.adjustments.delete(entry.record.id);
                notifications.show({
                    color: "teal",
                    message: "Activity deleted.",
                });
            },
        });
    };

    return (
        <div className="detail-page">
            <Link to="/filaments" className="back-link">
                <IconArrowLeft size={16} aria-hidden="true" />
                Filament library
            </Link>

            <PageHeader
                title={spool.name}
                description={`${getMaterialName(spool)}${spool.brand ? ` · ${spool.brand}` : ""} · Added ${formatDate(spool.createdAt)}`}
                actions={
                    <>
                        <Button
                            variant="default"
                            leftSection={<IconEdit size={17} />}
                            onClick={editModal.open}
                        >
                            Edit
                        </Button>
                        <Button
                            variant="default"
                            leftSection={
                                <IconAdjustmentsHorizontal size={17} />
                            }
                            onClick={() => openAdjustment()}
                            disabled={Boolean(spool.archivedAt)}
                        >
                            Adjust stock
                        </Button>
                        <Button
                            leftSection={<IconPrinter size={17} />}
                            onClick={() => openPrint()}
                            disabled={Boolean(spool.archivedAt)}
                        >
                            Add print
                        </Button>
                    </>
                }
            />

            {spool.archivedAt ? (
                <div className="archive-notice" role="status">
                    <span className="archive-notice-icon" aria-hidden="true">
                        <IconArchive size={19} />
                    </span>
                    <div className="archive-notice-copy">
                        <strong>This spool is archived</strong>
                        <p>
                            Restore it before adding prints or stock
                            adjustments.
                        </p>
                    </div>
                    <Button
                        size="xs"
                        variant="default"
                        leftSection={<IconRestore size={15} />}
                        onClick={toggleArchive}
                    >
                        Restore spool
                    </Button>
                </div>
            ) : null}

            <div className="detail-overview">
                <section
                    className={`stock-hero editorial-detail-hero${isBelowZero ? " stock-hero--danger" : ""}${spool.archivedAt ? " stock-hero--archived" : ""}`}
                    aria-label={`${spool.name} stock summary`}
                >
                    <div className="stock-hero-head">
                        <p className="stock-label">Remaining filament</p>
                        <p
                            className={`stock-state${isLow ? " is-warning" : ""}${isBelowZero ? " is-danger" : ""}${spool.archivedAt ? " is-muted" : ""}`}
                        >
                            <span aria-hidden="true" />
                            {stockLabel}
                        </p>
                    </div>

                    <div className="stock-hero-value">
                        <strong className="stock-total">
                            <strong>{amount}</strong>
                            <span>{unit}</span>
                        </strong>
                        <p className="stock-note">{balanceNote}</p>
                    </div>

                    <div className="stock-meter">
                        <div
                            className="stock-progress"
                            role="progressbar"
                            aria-label={`${spool.name} remaining filament`}
                            aria-valuemin={0}
                            aria-valuemax={100}
                            aria-valuenow={Math.round(progress)}
                            aria-valuetext={`Recorded balance ${formatGrams(balance)}, ${percentLabel} of starting weight`}
                        >
                            <span
                                style={{
                                    width: `${Math.max(0, Math.min(100, progress))}%`,
                                }}
                            />
                        </div>
                        <div className="stock-meter-copy">
                            <strong>{percentLabel} of starting weight</strong>
                            <span>
                                {getMaterialName(spool)}
                                {spool.brand ? ` · ${spool.brand}` : ""}
                            </span>
                        </div>
                    </div>

                    <div className="stock-hero-foot editorial-detail-stats">
                        <div>
                            <span>Printed</span>
                            <strong>{formatGrams(printedWeight)}</strong>
                            <small>
                                {spoolPrints.length} print{" "}
                                {spoolPrints.length === 1
                                    ? "record"
                                    : "records"}
                            </small>
                        </div>
                        <div>
                            <span>Est. cost</span>
                            <strong>
                                {estimatedCost !== undefined
                                    ? formatMoney(
                                          estimatedCost,
                                          spool.purchaseCurrency,
                                      )
                                    : "Not priced"}
                            </strong>
                            <small>Based on recorded prints</small>
                        </div>
                        <div>
                            <span>Activity</span>
                            <strong>{entries.length}</strong>
                            <small>
                                {spoolAdjustments.length} stock{" "}
                                {spoolAdjustments.length === 1
                                    ? "adjustment"
                                    : "adjustments"}
                            </small>
                        </div>
                    </div>
                </section>

                <section
                    className="detail-facts"
                    aria-labelledby="filament-details-heading"
                >
                    <header className="detail-card-head">
                        <div>
                            <h2 id="filament-details-heading">
                                Filament details
                            </h2>
                            <p>Material, cost, and purchase notes.</p>
                        </div>
                        <Tooltip
                            label={
                                spool.archivedAt
                                    ? "Restore spool"
                                    : "Archive spool"
                            }
                        >
                            <ActionIcon
                                variant="subtle"
                                color="gray"
                                className="fact-archive-button"
                                onClick={toggleArchive}
                                aria-label={
                                    spool.archivedAt
                                        ? "Restore spool"
                                        : "Archive spool"
                                }
                            >
                                {spool.archivedAt ? (
                                    <IconRestore size={19} />
                                ) : (
                                    <IconArchive size={19} />
                                )}
                            </ActionIcon>
                        </Tooltip>
                    </header>

                    <dl className="fact-list">
                        <div className="fact-row">
                            <dt>
                                <IconDisc size={18} aria-hidden="true" />
                                Material
                            </dt>
                            <dd>{getMaterialName(spool)}</dd>
                        </div>
                        <div className="fact-row">
                            <dt>
                                <IconScale size={18} aria-hidden="true" />
                                Starting weight
                            </dt>
                            <dd>{formatGrams(spool.initialWeightG)}</dd>
                        </div>
                        <div className="fact-row">
                            <dt>
                                <IconCoin size={18} aria-hidden="true" />
                                Purchase price
                            </dt>
                            <dd>
                                <strong>
                                    {spool.purchasePrice !== undefined
                                        ? formatMoney(
                                              spool.purchasePrice,
                                              spool.purchaseCurrency,
                                          )
                                        : "Not provided"}
                                </strong>
                                {spool.purchasePrice !== undefined ? (
                                    <span>
                                        {formatMoney(
                                            spool.purchasePrice /
                                                spool.initialWeightG,
                                            spool.purchaseCurrency,
                                        )}{" "}
                                        per gram
                                    </span>
                                ) : (
                                    <span>
                                        Add a price to calculate print costs
                                    </span>
                                )}
                            </dd>
                        </div>
                        <div className="fact-row">
                            <dt>
                                <IconCalendar size={18} aria-hidden="true" />
                                Purchase date
                            </dt>
                            <dd>{formatDate(spool.purchaseDate)}</dd>
                        </div>
                        <div className="fact-row">
                            <dt>
                                <IconPalette size={18} aria-hidden="true" />
                                Color
                            </dt>
                            <dd className="fact-color">
                                {spool.color ? (
                                    <span
                                        className="fact-swatch"
                                        style={{ backgroundColor: spool.color }}
                                        aria-hidden="true"
                                    />
                                ) : null}
                                {spool.color || "Not provided"}
                            </dd>
                        </div>
                    </dl>

                    {spool.notes ? (
                        <div className="fact-notes">
                            <h3>Notes</h3>
                            <p>{spool.notes}</p>
                        </div>
                    ) : null}
                </section>
            </div>

            <section
                className="detail-activity"
                aria-labelledby="spool-history-heading"
            >
                <header className="detail-card-head activity-head">
                    <div>
                        <h2 id="spool-history-heading">Spool history</h2>
                        <p>Prints, waste, measurements, and stock changes.</p>
                    </div>
                    <Link
                        className="text-link"
                        to={`/history?spool=${spool.id}`}
                    >
                        View in full history
                        <IconArrowUpRight size={16} aria-hidden="true" />
                    </Link>
                </header>

                {entries.length ? (
                    <div className="detail-activity-scroll">
                        <ol className="detail-activity-list">
                            {entries.map((entry) => (
                                <ActivityRow
                                    key={`${entry.type}-${entry.record.id}`}
                                    entry={entry}
                                    spool={spool}
                                    onEdit={() =>
                                        entry.type === "print"
                                            ? openPrint(entry.record)
                                            : openAdjustment(entry.record)
                                    }
                                    onDelete={() => removeEntry(entry)}
                                />
                            ))}
                        </ol>
                    </div>
                ) : (
                    <div className="detail-empty">
                        <span className="detail-empty-icon" aria-hidden="true">
                            <IconPrinter size={23} />
                        </span>
                        <div>
                            <h3>No activity for this spool yet</h3>
                            <p>Add a print to start its usage history.</p>
                        </div>
                        <Button
                            size="sm"
                            onClick={() => openPrint()}
                            disabled={Boolean(spool.archivedAt)}
                        >
                            Add first print
                        </Button>
                    </div>
                )}
            </section>

            <SpoolFormModal
                opened={editOpened}
                onClose={editModal.close}
                spool={spool}
            />
            <PrintFormModal
                opened={printOpened}
                onClose={printModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingPrint}
                initialSpoolId={spool.id}
                lockSpool
            />
            <AdjustmentFormModal
                opened={adjustmentOpened}
                onClose={adjustmentModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingAdjustment}
                initialSpoolId={spool.id}
                lockSpool
            />
        </div>
    );
}

function ActivityRow({
    entry,
    spool,
    onEdit,
    onDelete,
}: {
    entry: LedgerEntry;
    spool: Spool;
    onEdit: () => void;
    onDelete: () => void;
}) {
    const isPrint = entry.type === "print";
    const print = isPrint ? entry.record : undefined;
    const adjustment = !isPrint ? entry.record : undefined;
    const printCost = print ? getEstimatedPrintCost(spool, print) : undefined;
    const title = print ? print.projectName : (adjustment?.reason ?? "");
    const detail = print
        ? `${print.quantity} × ${formatGrams(print.gramsPerItem)} · Est. ${
              printCost !== undefined
                  ? formatMoney(printCost, spool.purchaseCurrency)
                  : "not priced"
          }`
        : adjustment?.kind === "set"
          ? "Measured remaining weight"
          : `${adjustment?.kind === "add" ? "Added to" : "Removed from"} stock`;
    const change = print
        ? `-${formatGrams(getPrintTotal(print))}`
        : adjustment?.kind === "set"
          ? `Set to ${formatGrams(adjustment.amountG)}`
          : `${adjustment?.kind === "add" ? "+" : "-"}${formatGrams(adjustment?.amountG ?? 0)}`;
    const positive = adjustment?.kind === "add";
    const neutral = adjustment?.kind === "set";

    return (
        <li className="detail-activity-item">
            <span
                className={`activity-icon ${isPrint ? "is-print" : "is-adjustment"}`}
                aria-hidden="true"
            >
                {isPrint ? (
                    <IconPrinter size={18} />
                ) : (
                    <IconAdjustmentsHorizontal size={18} />
                )}
            </span>
            <div className="activity-copy">
                <div className="activity-title-line">
                    <h3>{title}</h3>
                    <span
                        className={`activity-kind ${isPrint ? "is-print" : "is-adjustment"}`}
                    >
                        {isPrint ? "Print" : "Stock adjustment"}
                    </span>
                </div>
                <p>
                    {detail} · {formatDateTime(entry.occurredAt)}
                </p>
            </div>
            <span
                className={`activity-change${positive ? " is-positive" : ""}${neutral ? " is-neutral" : ""}`}
            >
                {change}
            </span>
            <Menu position="bottom-end" shadow="md" width={160}>
                <Menu.Target>
                    <ActionIcon
                        variant="subtle"
                        color="gray"
                        className="activity-menu-button"
                        aria-label="Activity actions"
                    >
                        <IconDots size={18} />
                    </ActionIcon>
                </Menu.Target>
                <Menu.Dropdown>
                    <Menu.Item
                        leftSection={<IconEdit size={15} />}
                        onClick={onEdit}
                    >
                        Edit
                    </Menu.Item>
                    <Menu.Item
                        color="red"
                        leftSection={<IconTrash size={15} />}
                        onClick={onDelete}
                    >
                        Delete
                    </Menu.Item>
                </Menu.Dropdown>
            </Menu>
        </li>
    );
}
