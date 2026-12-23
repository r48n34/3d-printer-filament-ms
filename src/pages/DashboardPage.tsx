import { Button, Skeleton } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconArrowRight,
    IconPlus,
    IconPrinter,
} from "@tabler/icons-react";
import { useState } from "react";
import { Link } from "react-router-dom";

import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { PrintFormDrawer } from "../components/PrintFormDrawer";
import { SpoolFormDrawer } from "../components/SpoolFormDrawer";
import { SpoolTable } from "../components/SpoolTable";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import type { Spool } from "../types";
import { getSpoolArchiveCopy } from "../utils/archiveCopy";
import { getStockPercent } from "../utils/filament";

export function DashboardPage() {
    const { spools, prints, adjustments, balanceBySpool, loading } =
        useInventoryData();
    const activeSpools = spools.filter((spool) => !spool.archivedAt);
    const archivedCount = spools.length - activeSpools.length;
    const hasActiveSpools = activeSpools.length > 0;
    const hasArchivedOnly = !loading && !hasActiveSpools && archivedCount > 0;
    const [spoolOpened, spoolModal] = useDisclosure(false);
    const [printOpened, printModal] = useDisclosure(false);
    const [editingSpool, setEditingSpool] = useState<Spool>();

    const overviewSpools = [...activeSpools]
        .sort((first, second) => {
            const firstPercent = getStockPercent(
                balanceBySpool.get(first.id) ?? 0,
                first.initialWeightG,
            );
            const secondPercent = getStockPercent(
                balanceBySpool.get(second.id) ?? 0,
                second.initialWeightG,
            );
            return (
                firstPercent - secondPercent ||
                first.name.localeCompare(second.name)
            );
        })
        .slice(0, 5);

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
        <div className="page-stack overview-page">
            <PageHeader
                title="Overview"
                actions={
                    !loading && hasActiveSpools ? (
                        <>
                            <Button
                                variant="default"
                                leftSection={<IconPlus size={17} />}
                                onClick={openCreateSpool}
                            >
                                Add spool
                            </Button>
                            <Button
                                leftSection={<IconPrinter size={17} />}
                                onClick={printModal.open}
                            >
                                Log print
                            </Button>
                        </>
                    ) : undefined
                }
            />

            {loading ? (
                <Skeleton
                    height={310}
                    radius={16}
                    aria-label="Loading overview"
                />
            ) : hasActiveSpools ? (
                <section
                    className="content-section"
                    aria-labelledby="overview-filaments-title"
                >
                    <div className="section-heading">
                        <h2 id="overview-filaments-title">Filaments</h2>
                        <Link to="/filaments" className="text-link">
                            All filaments
                            <IconArrowRight size={16} aria-hidden="true" />
                        </Link>
                    </div>
                    <SpoolTable
                        spools={overviewSpools}
                        balanceBySpool={balanceBySpool}
                        onEdit={openEditSpool}
                        onArchive={toggleArchive}
                        label="Lowest-stock active filaments"
                    />
                </section>
            ) : (
                <EmptyState
                    title={
                        hasArchivedOnly ? "No active spools" : "No spools yet"
                    }
                    description={
                        hasArchivedOnly
                            ? "Restore an archived spool from Filaments or add a new one."
                            : "Add a spool to start tracking filament."
                    }
                    actionLabel="Add spool"
                    onAction={openCreateSpool}
                />
            )}

            <SpoolFormDrawer
                opened={spoolOpened}
                onClose={spoolModal.close}
                spool={editingSpool}
            />
            <PrintFormDrawer
                opened={printOpened}
                onClose={printModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
            />
        </div>
    );
}
