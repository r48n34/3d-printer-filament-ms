import {
    ActionIcon,
    Button,
    Popover,
    SegmentedControl,
    Select,
    Skeleton,
    TextInput,
} from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconAdjustmentsHorizontal,
    IconPlus,
    IconSearch,
    IconX,
} from "@tabler/icons-react";
import { useState } from "react";

import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { SpoolFormDrawer } from "../components/SpoolFormDrawer";
import { SpoolTable } from "../components/SpoolTable";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import { MATERIALS, type Spool } from "../types";
import { getSpoolArchiveCopy } from "../utils/archiveCopy";
import { getMaterialName } from "../utils/filament";

export function FilamentsPage() {
    const { spools, balanceBySpool, loading } = useInventoryData();
    const [opened, modal] = useDisclosure(false);
    const [filtersOpened, filters] = useDisclosure(false);
    const [editing, setEditing] = useState<Spool>();
    const [search, setSearch] = useState("");
    const [status, setStatus] = useState("active");
    const [material, setMaterial] = useState<string | null>(null);

    const filtered = spools.filter((spool) => {
        const matchesStatus =
            status === "all" ||
            (status === "archived" ? spool.archivedAt : !spool.archivedAt);
        const term = search.trim().toLowerCase();
        const matchesSearch =
            !term ||
            [spool.name, spool.brand, getMaterialName(spool)].some((value) =>
                value?.toLowerCase().includes(term),
            );
        const matchesMaterial = !material || spool.material === material;
        return matchesStatus && matchesSearch && matchesMaterial;
    });
    const hasFilters = Boolean(
        search.trim() || material || status !== "active",
    );
    const naturalEmpty =
        spools.length > 0 && status === "active" && !search.trim() && !material;

    const openCreate = () => {
        setEditing(undefined);
        modal.open();
    };

    const openEdit = (spool: Spool) => {
        setEditing(spool);
        modal.open();
    };

    const clearFilters = () => {
        setSearch("");
        setMaterial(null);
        setStatus("active");
    };

    const toggleArchive = (spool: Spool) => {
        const restoring = Boolean(spool.archivedAt);
        const copy = getSpoolArchiveCopy(spool.name, restoring);
        modals.openConfirmModal({
            title: copy.title,
            children: copy.message,
            labels: {
                confirm: copy.confirmLabel,
                cancel: copy.cancelLabel,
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
                    message: restoring ? "Spool restored." : "Spool archived.",
                });
            },
        });
    };

    return (
        <div className="page-stack filaments-page">
            <PageHeader
                title="Filaments"
                actions={
                    !loading && spools.length > 0 ? (
                        <Button
                            leftSection={<IconPlus size={17} />}
                            onClick={openCreate}
                        >
                            Add spool
                        </Button>
                    ) : undefined
                }
            />

            <div
                className="filter-toolbar"
                role="search"
                aria-label="Filter filaments"
            >
                <TextInput
                    className="search-field"
                    aria-label="Search filaments"
                    placeholder="Search filaments"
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
                <div className="filter-status">
                    <SegmentedControl
                        aria-label="Spool status"
                        value={status}
                        onChange={setStatus}
                        data={[
                            { label: "Active", value: "active" },
                            { label: "Archived", value: "archived" },
                            { label: "All", value: "all" },
                        ]}
                    />
                </div>
                <Popover
                    opened={filtersOpened}
                    onChange={filters.toggle}
                    position="bottom-end"
                    width={280}
                    shadow="md"
                >
                    <Popover.Target>
                        <Button
                            className="filter-button"
                            variant={material ? "light" : "default"}
                            leftSection={
                                <IconAdjustmentsHorizontal size={17} />
                            }
                            onClick={filters.toggle}
                        >
                            {material ? `Material: ${material}` : "Filters"}
                        </Button>
                    </Popover.Target>
                    <Popover.Dropdown className="filter-popover">
                        <Select
                            label="Material"
                            placeholder="All materials"
                            clearable
                            searchable
                            data={[...MATERIALS]}
                            value={material}
                            onChange={(value) => {
                                setMaterial(value);
                                filters.close();
                            }}
                        />
                    </Popover.Dropdown>
                </Popover>
            </div>

            {!loading && spools.length > 0 ? (
                <div className="results-line">
                    <p>
                        {filtered.length}{" "}
                        {filtered.length === 1 ? "spool" : "spools"}
                    </p>
                    {hasFilters ? (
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

            {loading ? (
                <Skeleton
                    height={312}
                    radius={12}
                    aria-label="Loading filaments"
                />
            ) : filtered.length ? (
                <SpoolTable
                    spools={filtered}
                    balanceBySpool={balanceBySpool}
                    onEdit={openEdit}
                    onArchive={toggleArchive}
                />
            ) : (
                <EmptyState
                    title={
                        spools.length === 0
                            ? "No spools yet"
                            : naturalEmpty
                              ? "No active spools"
                              : "No matching spools"
                    }
                    description={
                        spools.length === 0
                            ? "Add a spool to start tracking filament."
                            : naturalEmpty
                              ? "Switch to Archived to see your saved spools."
                              : "Try another search or filter."
                    }
                    actionLabel={
                        spools.length === 0
                            ? "Add spool"
                            : naturalEmpty
                              ? "View archived"
                              : hasFilters
                                ? "Clear filters"
                                : undefined
                    }
                    onAction={
                        spools.length === 0
                            ? openCreate
                            : naturalEmpty
                              ? () => setStatus("archived")
                              : hasFilters
                                ? clearFilters
                                : undefined
                    }
                />
            )}

            <SpoolFormDrawer
                opened={opened}
                onClose={modal.close}
                spool={editing}
            />
        </div>
    );
}
