import {
    Button,
    SegmentedControl,
    Select,
    Skeleton,
    TextInput,
} from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import { IconPlus, IconSearch } from "@tabler/icons-react";
import { useState } from "react";
import { useNavigate } from "react-router-dom";

import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { SpoolCard } from "../components/SpoolCard";
import { SpoolFormModal } from "../components/SpoolFormModal";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import { MATERIALS, type Spool } from "../types";
import { getMaterialName } from "../utils/filament";

export function FilamentsPage() {
    const { spools, balanceBySpool, loading } = useInventoryData();
    const [opened, modal] = useDisclosure(false);
    const [editing, setEditing] = useState<Spool>();
    const [search, setSearch] = useState("");
    const [status, setStatus] = useState("active");
    const [material, setMaterial] = useState<string | null>(null);
    const navigate = useNavigate();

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

    const openCreate = () => {
        setEditing(undefined);
        modal.open();
    };

    const openEdit = (spool: Spool) => {
        setEditing(spool);
        modal.open();
    };

    const toggleArchive = (spool: Spool) => {
        const restoring = Boolean(spool.archivedAt);
        modals.openConfirmModal({
            title: restoring ? "Restore this spool?" : "Archive this spool?",
            children: restoring
                ? `${spool.name} will be available when recording new prints.`
                : `${spool.name} will be hidden from new print forms, but its complete history stays intact.`,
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

    const hasFilters = Boolean(
        search.trim() || material || status !== "active",
    );

    return (
        <div className="page-stack">
            <PageHeader
                title="Filament library"
                description="Every physical spool, its details, and its live balance."
                actions={
                    <Button
                        leftSection={<IconPlus size={18} />}
                        onClick={openCreate}
                    >
                        Add spool
                    </Button>
                }
            />

            <div className="filter-panel catalog-filters">
                <TextInput
                    className="filter-search"
                    label="Search"
                    placeholder="Name, brand, or material"
                    leftSection={<IconSearch size={17} />}
                    value={search}
                    onChange={(event) => setSearch(event.currentTarget.value)}
                />
                <Select
                    className="filter-select"
                    label="Material"
                    placeholder="All materials"
                    clearable
                    data={[...MATERIALS]}
                    value={material}
                    onChange={setMaterial}
                />
                <div className="filter-status">
                    <span className="filter-label">Status</span>
                    <SegmentedControl
                        value={status}
                        onChange={setStatus}
                        data={[
                            { label: "Active", value: "active" },
                            { label: "Archived", value: "archived" },
                            { label: "All", value: "all" },
                        ]}
                    />
                </div>
            </div>

            {!loading && spools.length > 0 ? (
                <div className="results-line">
                    <p>
                        Showing <strong>{filtered.length}</strong>{" "}
                        {filtered.length === 1 ? "spool" : "spools"}
                        {status !== "all"
                            ? ` · ${status === "active" ? "Active" : "Archived"}`
                            : " · All statuses"}
                    </p>
                    {hasFilters ? (
                        <button
                            type="button"
                            className="text-button"
                            onClick={() => {
                                setSearch("");
                                setMaterial(null);
                                setStatus("active");
                            }}
                        >
                            Reset filters
                        </button>
                    ) : null}
                </div>
            ) : null}

            {loading ? (
                <div className="spool-grid">
                    {Array.from({ length: 6 }, (_, index) => (
                        <Skeleton key={index} height={260} radius={26} />
                    ))}
                </div>
            ) : filtered.length ? (
                <div className="spool-grid">
                    {filtered.map((spool) => (
                        <SpoolCard
                            key={spool.id}
                            spool={spool}
                            balance={balanceBySpool.get(spool.id) ?? 0}
                            onEdit={() => openEdit(spool)}
                            onArchive={() => toggleArchive(spool)}
                            onOpen={() => navigate(`/filaments/${spool.id}`)}
                        />
                    ))}
                </div>
            ) : (
                <EmptyState
                    title={
                        spools.length
                            ? "No matching spools"
                            : "Your shelf is empty"
                    }
                    description={
                        spools.length
                            ? "Try changing the search or filters to find what you’re looking for."
                            : "Add a physical spool to start tracking your filament."
                    }
                    actionLabel={
                        !spools.length
                            ? "Add filament spool"
                            : hasFilters
                              ? "Reset filters"
                              : undefined
                    }
                    onAction={
                        !spools.length
                            ? openCreate
                            : hasFilters
                              ? () => {
                                    setSearch("");
                                    setMaterial(null);
                                    setStatus("active");
                                }
                              : undefined
                    }
                />
            )}
            <SpoolFormModal
                opened={opened}
                onClose={modal.close}
                spool={editing}
            />
        </div>
    );
}
