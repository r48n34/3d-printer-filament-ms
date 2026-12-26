import {
    ActionIcon,
    Button,
    Menu,
    Popover,
    Select,
    TextInput,
} from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconAdjustmentsHorizontal,
    IconDots,
    IconEdit,
    IconFilter,
    IconLayersSubtract,
    IconPrinter,
    IconSearch,
    IconTrash,
    IconX,
} from "@tabler/icons-react";
import dayjs from "dayjs";
import { useState } from "react";
import { useSearchParams } from "react-router-dom";

import { AdjustmentFormDrawer } from "../components/AdjustmentFormDrawer";
import { AmsPrintFormDrawer } from "../components/AmsPrintFormDrawer";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { PrintFormDrawer } from "../components/PrintFormDrawer";
import { SpoolSwatch } from "../components/SpoolSwatch";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import { deleteAmsPrint } from "../services/printRecords";
import type {
    AdjustmentRecord,
    LedgerEntry,
    PrintRecord,
    Spool,
} from "../types";
import {
    getEstimatedPrintCost,
    getLedgerEntries,
    getPrintTotal,
} from "../utils/filament";
import { formatDateTime, formatGrams, formatPrice } from "../utils/format";

type HistoryDisplayItem =
    | { kind: "single"; key: string; entry: LedgerEntry }
    | { kind: "ams"; key: string; amsPrintId: string; prints: PrintRecord[] };

function groupHistoryEntries(entries: LedgerEntry[]): HistoryDisplayItem[] {
    const result: HistoryDisplayItem[] = [];
    const amsMap = new Map<string, PrintRecord[]>();
    for (const entry of entries) {
        if (entry.type === "print" && entry.record.amsPrintId) {
            const batchId = entry.record.amsPrintId;
            const bucket = amsMap.get(batchId);
            if (!bucket) {
                const created = [entry.record];
                amsMap.set(batchId, created);
                result.push({
                    kind: "ams",
                    key: `ams-${batchId}`,
                    amsPrintId: batchId,
                    prints: created,
                });
            } else {
                bucket.push(entry.record);
            }
        } else {
            result.push({
                kind: "single",
                key: `${entry.type}-${entry.record.id}`,
                entry,
            });
        }
    }
    return result;
}

export function HistoryPage() {
    const { spools, prints, adjustments, amsGroups } = useInventoryData();
    const [printOpened, printModal] = useDisclosure(false);
    const [amsOpened, amsModal] = useDisclosure(false);
    const [adjustmentOpened, adjustmentModal] = useDisclosure(false);
    const [filtersOpened, filters] = useDisclosure(false);
    const [editingPrint, setEditingPrint] = useState<PrintRecord>();
    const [editingAmsPrintId, setEditingAmsPrintId] = useState<string>();
    const [editingAdjustment, setEditingAdjustment] =
        useState<AdjustmentRecord>();
    const [searchParams] = useSearchParams();
    const [type, setType] = useState<string | null>(null);
    const [spoolId, setSpoolId] = useState<string | null>(
        searchParams.get("spool"),
    );
    const [search, setSearch] = useState("");
    const [dateRange, setDateRange] = useState<[string | null, string | null]>([
        null,
        null,
    ]);

    const allEntries = getLedgerEntries(prints, adjustments).reverse();
    const entries = allEntries.filter((entry) => {
        if (type && entry.type !== type) return false;
        if (spoolId && entry.record.spoolId !== spoolId) return false;
        if (
            dateRange[0] &&
            dayjs(entry.occurredAt).isBefore(dayjs(dateRange[0]).startOf("day"))
        )
            return false;
        if (
            dateRange[1] &&
            dayjs(entry.occurredAt).isAfter(dayjs(dateRange[1]).endOf("day"))
        )
            return false;
        const term = search.trim().toLowerCase();
        if (!term) return true;
        const text =
            entry.type === "print"
                ? entry.record.projectName
                : entry.record.reason;
        return text.toLowerCase().includes(term);
    });
    const allDisplay = groupHistoryEntries(allEntries);
    const displayItems = groupHistoryEntries(entries);
    const activeSpools = spools.filter(({ archivedAt }) => !archivedAt);
    const hasActiveSpools = activeSpools.length > 0;
    const advancedFilterCount = [
        type,
        spoolId,
        dateRange[0],
        dateRange[1],
    ].filter(Boolean).length;
    const hasActiveFilters = Boolean(search.trim() || advancedFilterCount > 0);
    const hasAnyActivity = allDisplay.length > 0;

    const openPrint = (record?: PrintRecord) => {
        setEditingPrint(record);
        printModal.open();
    };

    const openAmsPrint = (amsPrintId: string) => {
        setEditingAmsPrintId(amsPrintId);
        amsModal.open();
    };

    const openAdjustment = (record?: AdjustmentRecord) => {
        setEditingAdjustment(record);
        adjustmentModal.open();
    };

    const clearFilters = () => {
        setSearch("");
        setType(null);
        setSpoolId(null);
        setDateRange([null, null]);
    };

    const remove = (entry: LedgerEntry) => {
        const label =
            entry.type === "print"
                ? entry.record.projectName
                : entry.record.reason;
        modals.openConfirmModal({
            title: "Delete this entry?",
            children: `“${label}” will be deleted and the balance recalculated.`,
            labels: { confirm: "Delete", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                if (entry.type === "print")
                    await db.prints.delete(entry.record.id);
                else await db.adjustments.delete(entry.record.id);
                notifications.show({
                    color: "teal",
                    message: "Entry deleted.",
                });
            },
        });
    };

    const removeAmsBatch = (amsPrintId: string, projectName: string) => {
        modals.openConfirmModal({
            title: "Delete this AMS print?",
            children: `All linked spool deductions for “${projectName}” will be deleted and balances recalculated.`,
            labels: { confirm: "Delete", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                await deleteAmsPrint(amsPrintId);
                notifications.show({
                    color: "teal",
                    message: "AMS print deleted.",
                });
            },
        });
    };

    return (
        <div className="page-stack history-page">
            <PageHeader
                title="History"
                actions={
                    hasActiveSpools ? (
                        <>
                            <Button
                                variant="default"
                                leftSection={
                                    <IconAdjustmentsHorizontal size={17} />
                                }
                                onClick={() => openAdjustment()}
                            >
                                Adjust stock
                            </Button>
                            <Button
                                leftSection={<IconPrinter size={17} />}
                                onClick={() => openPrint()}
                            >
                                Log print
                            </Button>
                        </>
                    ) : undefined
                }
            />

            <div
                className="filter-toolbar filter-toolbar--history"
                role="search"
                aria-label="Filter history"
            >
                <TextInput
                    className="search-field"
                    aria-label="Search activity"
                    placeholder="Search activity"
                    leftSection={<IconSearch size={17} />}
                    rightSection={
                        search ? (
                            <ActionIcon
                                size="sm"
                                variant="subtle"
                                color="gray"
                                aria-label="Clear search"
                                onClick={() => setSearch("")}
                            >
                                <IconX size={15} />
                            </ActionIcon>
                        ) : undefined
                    }
                    value={search}
                    onChange={(event) => setSearch(event.currentTarget.value)}
                />
                <Popover
                    opened={filtersOpened}
                    onChange={filters.toggle}
                    position="bottom-end"
                    width={340}
                    shadow="md"
                >
                    <Popover.Target>
                        <Button
                            className="filter-button"
                            variant={advancedFilterCount ? "light" : "default"}
                            leftSection={<IconFilter size={16} />}
                            onClick={filters.toggle}
                        >
                            {advancedFilterCount
                                ? `Filters (${advancedFilterCount})`
                                : "Filters"}
                        </Button>
                    </Popover.Target>
                    <Popover.Dropdown className="filter-popover">
                        <div className="filter-popover-fields">
                            <Select
                                label="Type"
                                placeholder="All activity"
                                clearable
                                data={[
                                    { value: "print", label: "Prints" },
                                    {
                                        value: "adjustment",
                                        label: "Adjustments",
                                    },
                                ]}
                                value={type}
                                onChange={setType}
                            />
                            <Select
                                label="Spool"
                                placeholder="All spools"
                                clearable
                                searchable
                                data={spools.map((spool) => ({
                                    value: spool.id,
                                    label: spool.name,
                                }))}
                                value={spoolId}
                                onChange={setSpoolId}
                            />
                            <div className="filter-date-grid">
                                <TextInput
                                    type="date"
                                    label="From"
                                    value={dateRange[0] ?? ""}
                                    max={dateRange[1] ?? undefined}
                                    onChange={(event) =>
                                        setDateRange([
                                            event.currentTarget.value || null,
                                            dateRange[1],
                                        ])
                                    }
                                />
                                <TextInput
                                    type="date"
                                    label="To"
                                    value={dateRange[1] ?? ""}
                                    min={dateRange[0] ?? undefined}
                                    onChange={(event) =>
                                        setDateRange([
                                            dateRange[0],
                                            event.currentTarget.value || null,
                                        ])
                                    }
                                />
                            </div>
                        </div>
                    </Popover.Dropdown>
                </Popover>
            </div>

            {hasAnyActivity ? (
                <div className="results-line">
                    <p>
                        {hasActiveFilters ? (
                            <>
                                Showing <strong>{displayItems.length}</strong>{" "}
                                of {allDisplay.length}
                            </>
                        ) : (
                            <>
                                {allDisplay.length}{" "}
                                {allDisplay.length === 1 ? "entry" : "entries"}
                            </>
                        )}
                    </p>
                    {hasActiveFilters ? (
                        <button
                            type="button"
                            className="text-button"
                            onClick={clearFilters}
                        >
                            Clear filters
                        </button>
                    ) : null}
                </div>
            ) : null}

            {entries.length ? (
                <div className="table-wrap">
                    <table className="data-table history-table">
                        <caption className="sr-only">
                            Print and stock adjustment history
                        </caption>
                        <thead>
                            <tr>
                                <th scope="col">Activity</th>
                                <th scope="col">Spool</th>
                                <th scope="col">Date</th>
                                <th scope="col">Change</th>
                                <th scope="col">Cost</th>
                                <th scope="col">
                                    <span className="sr-only">Actions</span>
                                </th>
                            </tr>
                        </thead>
                        <tbody>
                            {displayItems.map((item) =>
                                item.kind === "single" ? (
                                    <HistoryRow
                                        key={item.key}
                                        entry={item.entry}
                                        spool={spools.find(
                                            ({ id }) =>
                                                id ===
                                                item.entry.record.spoolId,
                                        )}
                                        onEdit={() =>
                                            item.entry.type === "print"
                                                ? openPrint(item.entry.record)
                                                : openAdjustment(
                                                      item.entry.record,
                                                  )
                                        }
                                        onDelete={() => remove(item.entry)}
                                    />
                                ) : (
                                    <AmsHistoryRow
                                        key={item.key}
                                        records={item.prints}
                                        spools={spools}
                                        onEdit={() =>
                                            openAmsPrint(item.amsPrintId)
                                        }
                                        onDelete={() =>
                                            removeAmsBatch(
                                                item.amsPrintId,
                                                item.prints[0]?.projectName ??
                                                    "AMS print",
                                            )
                                        }
                                    />
                                ),
                            )}
                        </tbody>
                    </table>
                </div>
            ) : (
                <EmptyState
                    title={
                        hasAnyActivity
                            ? "No matching activity"
                            : "No activity yet"
                    }
                    description={
                        hasAnyActivity
                            ? "Try another search or filter."
                            : !spools.length
                              ? "Add a spool before logging a print or stock change."
                              : hasActiveSpools
                                ? "Log a print or adjust stock to see it here."
                                : "Restore a spool or add a new one to start recording activity."
                    }
                    actionLabel={
                        hasAnyActivity
                            ? hasActiveFilters
                                ? "Clear filters"
                                : undefined
                            : undefined
                    }
                    onAction={
                        hasAnyActivity
                            ? hasActiveFilters
                                ? clearFilters
                                : undefined
                            : undefined
                    }
                />
            )}

            <PrintFormDrawer
                opened={printOpened}
                onClose={printModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingPrint}
            />
            <AmsPrintFormDrawer
                opened={amsOpened}
                onClose={amsModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                amsGroups={amsGroups}
                amsPrintId={editingAmsPrintId}
            />
            <AdjustmentFormDrawer
                opened={adjustmentOpened}
                onClose={adjustmentModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingAdjustment}
            />
        </div>
    );
}

function entryDetails(entry: LedgerEntry) {
    if (entry.type === "print") {
        return {
            title: entry.record.projectName,
            detail: `${entry.record.quantity} × ${formatGrams(entry.record.gramsPerItem)}`,
            change: `−${formatGrams(getPrintTotal(entry.record))}`,
            positive: false,
            neutral: false,
        };
    }
    const change =
        entry.record.kind === "add"
            ? `+${formatGrams(entry.record.amountG)}`
            : entry.record.kind === "remove"
              ? `−${formatGrams(entry.record.amountG)}`
              : `Set ${formatGrams(entry.record.amountG)}`;
    return {
        title: entry.record.reason,
        detail:
            entry.record.kind === "set"
                ? "Measured weight"
                : entry.record.kind === "add"
                  ? "Added to stock"
                  : "Removed from stock",
        change,
        positive: entry.record.kind === "add",
        neutral: entry.record.kind === "set",
    };
}

function AmsHistoryRow({
    records,
    spools,
    onEdit,
    onDelete,
}: {
    records: PrintRecord[];
    spools: Spool[];
    onEdit: () => void;
    onDelete: () => void;
}) {
    const first = records[0];
    const spoolsById = new Map(spools.map((spool) => [spool.id, spool]));
    const totalUsed = records.reduce(
        (sum, record) => sum + getPrintTotal(record),
        0,
    );
    const pricedCosts = records
        .map((record) => {
            const spool = spoolsById.get(record.spoolId);
            return spool ? getEstimatedPrintCost(spool, record) : undefined;
        })
        .filter((value): value is number => value !== undefined);
    const totalCost =
        pricedCosts.length > 0
            ? pricedCosts.reduce((sum, value) => sum + value, 0)
            : undefined;
    const spoolNames = records
        .map((record) => spoolsById.get(record.spoolId)?.name ?? "Missing")
        .join(", ");

    return (
        <tr className="history-row">
            <td className="history-cell-activity">
                <div className="history-activity">
                    <span className="activity-icon is-print" aria-hidden="true">
                        <IconLayersSubtract size={17} />
                    </span>
                    <div className="history-activity-copy">
                        <h3>{first.projectName}</h3>
                        <p>
                            AMS · {records.length}{" "}
                            {records.length === 1 ? "spool" : "spools"} ·{" "}
                            {first.quantity}×
                        </p>
                    </div>
                </div>
            </td>
            <td className="history-cell-spool" data-label="Spool">
                <div className="history-spool">
                    <span className="ams-inline-swatches">
                        {records.slice(0, 5).map((record) => (
                            <SpoolSwatch
                                key={record.id}
                                size="small"
                                color={spoolsById.get(record.spoolId)?.color}
                            />
                        ))}
                    </span>
                    <span>{spoolNames}</span>
                </div>
            </td>
            <td className="history-cell-date">
                <time dateTime={first.printedAt}>
                    {formatDateTime(first.printedAt)}
                </time>
            </td>
            <td className="history-cell-change" data-label="Change">
                <strong className="history-change">
                    −{formatGrams(totalUsed)}
                </strong>
            </td>
            <td className="history-cell-cost" data-label="Cost">
                <strong
                    className={totalCost === undefined ? "is-muted" : undefined}
                >
                    {totalCost !== undefined
                        ? formatPrice(totalCost)
                        : "Not priced"}
                </strong>
            </td>
            <td className="history-cell-actions">
                <Menu position="bottom-end" shadow="md" width={160}>
                    <Menu.Target>
                        <ActionIcon
                            variant="subtle"
                            color="gray"
                            size="md"
                            aria-label={`Actions for ${first.projectName}`}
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
            </td>
        </tr>
    );
}

function HistoryRow({
    entry,
    spool,
    onEdit,
    onDelete,
}: {
    entry: LedgerEntry;
    spool?: Spool;
    onEdit: () => void;
    onDelete: () => void;
}) {
    const details = entryDetails(entry);
    const isPrint = entry.type === "print";
    const estimatedCost =
        isPrint && spool
            ? getEstimatedPrintCost(spool, entry.record)
            : undefined;
    const costLabel = isPrint
        ? estimatedCost !== undefined
            ? formatPrice(estimatedCost)
            : "Not priced"
        : "—";

    return (
        <tr className="history-row">
            <td className="history-cell-activity">
                <div className="history-activity">
                    <span
                        className={`activity-icon${isPrint ? " is-print" : ""}`}
                        aria-hidden="true"
                    >
                        {isPrint ? (
                            <IconPrinter size={17} />
                        ) : (
                            <IconAdjustmentsHorizontal size={17} />
                        )}
                    </span>
                    <div className="history-activity-copy">
                        <h3>{details.title}</h3>
                        <p>{details.detail}</p>
                    </div>
                </div>
            </td>
            <td className="history-cell-spool" data-label="Spool">
                <div className="history-spool">
                    {spool ? (
                        <SpoolSwatch size="small" color={spool.color} />
                    ) : null}
                    <span>{spool?.name ?? "Missing spool"}</span>
                </div>
            </td>
            <td className="history-cell-date">
                <time dateTime={entry.occurredAt}>
                    {formatDateTime(entry.occurredAt)}
                </time>
            </td>
            <td className="history-cell-change" data-label="Change">
                <strong
                    className={`history-change${details.positive ? " is-positive" : ""}${details.neutral ? " is-neutral" : ""}`}
                >
                    {details.change}
                </strong>
            </td>
            <td className="history-cell-cost" data-label="Cost">
                <strong
                    className={
                        isPrint && estimatedCost === undefined
                            ? "is-muted"
                            : undefined
                    }
                >
                    {costLabel}
                </strong>
            </td>
            <td className="history-cell-actions">
                <Menu position="bottom-end" shadow="md" width={160}>
                    <Menu.Target>
                        <ActionIcon
                            variant="subtle"
                            color="gray"
                            size="md"
                            aria-label={`Actions for ${details.title}`}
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
            </td>
        </tr>
    );
}
