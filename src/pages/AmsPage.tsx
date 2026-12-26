import { ActionIcon, Button, Menu, Skeleton } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconDots,
    IconEdit,
    IconLayersSubtract,
    IconPlus,
    IconPrinter,
    IconTrash,
} from "@tabler/icons-react";
import { useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";

import { AmsGroupFormDrawer } from "../components/AmsGroupFormDrawer";
import { AmsPrintFormDrawer } from "../components/AmsPrintFormDrawer";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { SpoolSwatch } from "../components/SpoolSwatch";
import { useInventoryData } from "../hooks/useInventoryData";
import { deleteAmsGroup, deleteAmsPrint } from "../services/printRecords";
import type { AmsGroup, PrintRecord } from "../types";
import { getEstimatedPrintCost, getPrintTotal } from "../utils/filament";
import { formatDateTime, formatGrams, formatPrice } from "../utils/format";

export function AmsPage() {
    const navigate = useNavigate();
    const { spools, prints, adjustments, amsGroups, balanceBySpool, loading } =
        useInventoryData();
    const [groupOpened, groupModal] = useDisclosure(false);
    const [printOpened, printModal] = useDisclosure(false);
    const [editingGroup, setEditingGroup] = useState<AmsGroup>();
    const [editingAmsPrintId, setEditingAmsPrintId] = useState<string>();
    const [initialGroupId, setInitialGroupId] = useState<string>();

    const spoolsById = useMemo(
        () => new Map(spools.map((spool) => [spool.id, spool])),
        [spools],
    );
    const activeSpools = spools.filter((spool) => !spool.archivedAt);

    const recentAmsPrints = useMemo(() => {
        const grouped = new Map<string, PrintRecord[]>();
        for (const print of prints) {
            if (!print.amsPrintId) continue;
            const bucket = grouped.get(print.amsPrintId) ?? [];
            bucket.push(print);
            grouped.set(print.amsPrintId, bucket);
        }
        return [...grouped.entries()]
            .sort(([, left], [, right]) =>
                (right[0]?.printedAt ?? "").localeCompare(
                    left[0]?.printedAt ?? "",
                ),
            )
            .slice(0, 8);
    }, [prints]);

    const openNewGroup = () => {
        setEditingGroup(undefined);
        groupModal.open();
    };

    const openEditGroup = (group: AmsGroup) => {
        setEditingGroup(group);
        groupModal.open();
    };

    const openLogAmsPrint = (groupId?: string) => {
        setEditingAmsPrintId(undefined);
        setInitialGroupId(groupId);
        printModal.open();
    };

    const openEditAmsPrint = (amsPrintId: string) => {
        setEditingAmsPrintId(amsPrintId);
        setInitialGroupId(undefined);
        printModal.open();
    };

    const confirmDeleteGroup = (group: AmsGroup) => {
        modals.openConfirmModal({
            title: "Delete this AMS group?",
            children: `“${group.name}” will be removed. Your spools and print history will not be affected.`,
            labels: { confirm: "Delete", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                await deleteAmsGroup(group.id);
                notifications.show({
                    color: "teal",
                    message: "AMS group deleted.",
                });
            },
        });
    };

    const confirmDeleteAmsPrint = (amsPrintId: string, name: string) => {
        modals.openConfirmModal({
            title: "Delete this AMS print?",
            children: `All linked spool deductions for “${name}” will be removed and returned to each spool.`,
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
        <div className="page-stack ams-page">
            <PageHeader
                title="AMS"
                description="Multi-color prints and optional reusable spool groups."
                actions={
                    !loading && activeSpools.length > 0 ? (
                        <>
                            <Button
                                variant="default"
                                leftSection={<IconPlus size={17} />}
                                onClick={openNewGroup}
                            >
                                New group
                            </Button>
                            <Button
                                leftSection={<IconPrinter size={17} />}
                                onClick={() => openLogAmsPrint()}
                            >
                                Log AMS print
                            </Button>
                        </>
                    ) : undefined
                }
            />

            {loading ? (
                <Skeleton height={260} radius={14} aria-label="Loading AMS" />
            ) : activeSpools.length === 0 ? (
                <EmptyState
                    title="No active spools"
                    description="Add or restore active spools before creating AMS groups or logging multi-color prints."
                    actionLabel="Go to filaments"
                    onAction={() => navigate("/filaments")}
                />
            ) : (
                <>
                    <section
                        className="content-section"
                        aria-labelledby="ams-groups-heading"
                    >
                        <div className="section-heading">
                            <h2 id="ams-groups-heading">Spool groups</h2>
                            <span className="ams-count-meta">
                                {amsGroups.length}{" "}
                                {amsGroups.length === 1 ? "group" : "groups"}
                            </span>
                        </div>

                        {amsGroups.length > 0 ? (
                            <div className="ams-group-grid">
                                {amsGroups.map((group) => (
                                    <article
                                        key={group.id}
                                        className="panel ams-group-card"
                                    >
                                        <div className="ams-group-card-head">
                                            <div>
                                                <h3>{group.name}</h3>
                                                <p>
                                                    {group.spoolIds.length}{" "}
                                                    {group.spoolIds.length === 1
                                                        ? "spool"
                                                        : "spools"}
                                                </p>
                                            </div>
                                            <Menu
                                                position="bottom-end"
                                                shadow="md"
                                                width={160}
                                            >
                                                <Menu.Target>
                                                    <ActionIcon
                                                        variant="subtle"
                                                        color="gray"
                                                        aria-label={`Actions for ${group.name}`}
                                                    >
                                                        <IconDots size={18} />
                                                    </ActionIcon>
                                                </Menu.Target>
                                                <Menu.Dropdown>
                                                    <Menu.Item
                                                        leftSection={
                                                            <IconEdit
                                                                size={15}
                                                            />
                                                        }
                                                        onClick={() =>
                                                            openEditGroup(group)
                                                        }
                                                    >
                                                        Edit group
                                                    </Menu.Item>
                                                    <Menu.Item
                                                        color="red"
                                                        leftSection={
                                                            <IconTrash
                                                                size={15}
                                                            />
                                                        }
                                                        onClick={() =>
                                                            confirmDeleteGroup(
                                                                group,
                                                            )
                                                        }
                                                    >
                                                        Delete group
                                                    </Menu.Item>
                                                </Menu.Dropdown>
                                            </Menu>
                                        </div>

                                        {group.notes ? (
                                            <p className="ams-group-notes">
                                                {group.notes}
                                            </p>
                                        ) : null}

                                        <div className="ams-slot-strip">
                                            {group.spoolIds.map(
                                                (spoolId, index) => {
                                                    const spool =
                                                        spoolsById.get(spoolId);
                                                    const balance =
                                                        balanceBySpool.get(
                                                            spoolId,
                                                        );
                                                    return (
                                                        <span
                                                            key={spoolId}
                                                            className="ams-slot-chip"
                                                        >
                                                            <span className="ams-slot-chip-num">
                                                                #{index + 1}
                                                            </span>
                                                            <SpoolSwatch
                                                                size="small"
                                                                color={
                                                                    spool?.color
                                                                }
                                                            />
                                                            <span className="ams-slot-chip-name">
                                                                {spool?.name ??
                                                                    "Unavailable"}
                                                            </span>
                                                            {balance !==
                                                            undefined ? (
                                                                <span className="ams-slot-chip-rem">
                                                                    {formatGrams(
                                                                        balance,
                                                                    )}
                                                                </span>
                                                            ) : null}
                                                        </span>
                                                    );
                                                },
                                            )}
                                        </div>

                                        <div className="ams-group-card-footer">
                                            <Button
                                                variant="default"
                                                size="sm"
                                                leftSection={
                                                    <IconPrinter size={16} />
                                                }
                                                onClick={() =>
                                                    openLogAmsPrint(group.id)
                                                }
                                            >
                                                Print with group
                                            </Button>
                                        </div>
                                    </article>
                                ))}
                            </div>
                        ) : (
                            <EmptyState
                                title="No AMS groups yet"
                                description="Groups are optional presets for loaded spools. Create one or log an AMS print directly."
                                actionLabel="New group"
                                onAction={openNewGroup}
                            />
                        )}
                    </section>

                    {recentAmsPrints.length > 0 ? (
                        <section
                            className="content-section"
                            aria-labelledby="ams-recent-heading"
                        >
                            <div className="section-heading">
                                <h2 id="ams-recent-heading">
                                    Recent AMS prints
                                </h2>
                            </div>
                            <div className="panel panel--flush">
                                <ol className="activity-list">
                                    {recentAmsPrints.map(
                                        ([amsPrintId, rows]) => {
                                            const first = rows[0];
                                            const totalG = rows.reduce(
                                                (sum, record) =>
                                                    sum + getPrintTotal(record),
                                                0,
                                            );
                                            const priced = rows
                                                .map((record) => {
                                                    const spool =
                                                        spoolsById.get(
                                                            record.spoolId,
                                                        );
                                                    return spool
                                                        ? getEstimatedPrintCost(
                                                              spool,
                                                              record,
                                                          )
                                                        : undefined;
                                                })
                                                .filter(
                                                    (v): v is number =>
                                                        v !== undefined,
                                                );
                                            const totalCost =
                                                priced.length > 0
                                                    ? priced.reduce(
                                                          (a, b) => a + b,
                                                          0,
                                                      )
                                                    : undefined;
                                            return (
                                                <li
                                                    key={amsPrintId}
                                                    className="activity-item"
                                                >
                                                    <span
                                                        className="activity-icon is-print"
                                                        aria-hidden="true"
                                                    >
                                                        <IconLayersSubtract
                                                            size={17}
                                                        />
                                                    </span>
                                                    <div className="activity-copy">
                                                        <h3>
                                                            {first.projectName}
                                                        </h3>
                                                        <p>
                                                            <span className="ams-inline-swatches">
                                                                {rows
                                                                    .slice(0, 6)
                                                                    .map(
                                                                        (
                                                                            record,
                                                                        ) => (
                                                                            <SpoolSwatch
                                                                                key={
                                                                                    record.id
                                                                                }
                                                                                size="small"
                                                                                color={
                                                                                    spoolsById.get(
                                                                                        record.spoolId,
                                                                                    )
                                                                                        ?.color
                                                                                }
                                                                            />
                                                                        ),
                                                                    )}
                                                            </span>
                                                            {rows.length}{" "}
                                                            {rows.length === 1
                                                                ? "spool"
                                                                : "spools"}{" "}
                                                            · {first.quantity}×
                                                            {totalCost !==
                                                            undefined
                                                                ? ` · ${formatPrice(totalCost)}`
                                                                : ""}{" "}
                                                            ·{" "}
                                                            <time
                                                                dateTime={
                                                                    first.printedAt
                                                                }
                                                            >
                                                                {formatDateTime(
                                                                    first.printedAt,
                                                                )}
                                                            </time>
                                                        </p>
                                                    </div>
                                                    <strong className="activity-change">
                                                        −{formatGrams(totalG)}
                                                    </strong>
                                                    <Menu
                                                        position="bottom-end"
                                                        shadow="md"
                                                        width={160}
                                                    >
                                                        <Menu.Target>
                                                            <ActionIcon
                                                                variant="subtle"
                                                                color="gray"
                                                                size="md"
                                                                aria-label={`Actions for ${first.projectName}`}
                                                            >
                                                                <IconDots
                                                                    size={18}
                                                                />
                                                            </ActionIcon>
                                                        </Menu.Target>
                                                        <Menu.Dropdown>
                                                            <Menu.Item
                                                                leftSection={
                                                                    <IconEdit
                                                                        size={
                                                                            15
                                                                        }
                                                                    />
                                                                }
                                                                onClick={() =>
                                                                    openEditAmsPrint(
                                                                        amsPrintId,
                                                                    )
                                                                }
                                                            >
                                                                Edit
                                                            </Menu.Item>
                                                            <Menu.Item
                                                                color="red"
                                                                leftSection={
                                                                    <IconTrash
                                                                        size={
                                                                            15
                                                                        }
                                                                    />
                                                                }
                                                                onClick={() =>
                                                                    confirmDeleteAmsPrint(
                                                                        amsPrintId,
                                                                        first.projectName,
                                                                    )
                                                                }
                                                            >
                                                                Delete
                                                            </Menu.Item>
                                                        </Menu.Dropdown>
                                                    </Menu>
                                                </li>
                                            );
                                        },
                                    )}
                                </ol>
                            </div>
                        </section>
                    ) : null}
                </>
            )}

            <AmsGroupFormDrawer
                opened={groupOpened}
                onClose={groupModal.close}
                spools={spools}
                balanceBySpool={balanceBySpool}
                group={editingGroup}
            />
            <AmsPrintFormDrawer
                opened={printOpened}
                onClose={printModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                amsGroups={amsGroups}
                amsPrintId={editingAmsPrintId}
                initialGroupId={initialGroupId}
            />
        </div>
    );
}
