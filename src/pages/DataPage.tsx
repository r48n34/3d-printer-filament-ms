import { Alert, Button, FileButton } from "@mantine/core";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconCheck,
    IconDownload,
    IconFileCheck,
    IconInfoCircle,
    IconLock,
    IconUpload,
} from "@tabler/icons-react";
import { useState } from "react";

import { PageHeader } from "../components/PageHeader";
import { useInventoryData } from "../hooks/useInventoryData";
import type { FilamentBackup } from "../types";
import {
    downloadBackup,
    parseBackup,
    replaceWithBackup,
} from "../utils/backup";
import { formatDateTime } from "../utils/format";

function countLabel(count: number, singular: string) {
    return `${count} ${count === 1 ? singular : `${singular}s`}`;
}

export function DataPage() {
    const { spools, prints, adjustments } = useInventoryData();
    const [preview, setPreview] = useState<FilamentBackup>();
    const [fileName, setFileName] = useState("");

    const exportData = async () => {
        await downloadBackup();
        notifications.show({
            color: "teal",
            title: "Backup downloaded",
            message: "Keep this JSON file somewhere safe.",
        });
    };

    const selectFile = async (file: File | null) => {
        if (!file) return;
        setFileName(file.name);
        try {
            setPreview(parseBackup(await file.text()));
        } catch (error) {
            setPreview(undefined);
            notifications.show({
                color: "red",
                title: "Could not read backup",
                message:
                    error instanceof Error
                        ? error.message
                        : "The backup is invalid.",
            });
        }
    };

    const restore = () => {
        if (!preview) return;
        modals.openConfirmModal({
            title: "Replace all local data?",
            children: (
                <div className="confirm-copy">
                    <p>
                        This will replace the current{" "}
                        {countLabel(spools.length, "spool")} and all related
                        history with the contents of{" "}
                        <strong>{fileName}</strong>.
                    </p>
                    <Alert color="orange" icon={<IconInfoCircle size={17} />}>
                        Download a backup first if you may need the current data
                        again.
                    </Alert>
                </div>
            ),
            labels: { confirm: "Replace and restore", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                try {
                    await replaceWithBackup(preview);
                    setPreview(undefined);
                    setFileName("");
                    notifications.show({
                        color: "teal",
                        title: "Backup restored",
                        message: "Your local data now matches this file.",
                    });
                } catch {
                    notifications.show({
                        color: "red",
                        title: "Restore failed",
                        message: "Your existing data was not changed.",
                    });
                }
            },
        });
    };

    return (
        <div className="page-stack data-page">
            <PageHeader
                title="Your local data"
                description="Back up or restore the complete workshop ledger."
            />

            <section className="privacy-banner" aria-labelledby="privacy-title">
                <div className="privacy-pattern" aria-hidden="true" />
                <span className="privacy-icon" aria-hidden="true">
                    <IconLock size={23} />
                </span>
                <div className="privacy-copy">
                    <h2 id="privacy-title">Private by design</h2>
                    <p>
                        Spoolbook stores its data in IndexedDB inside this
                        browser. Nothing is uploaded, but clearing browser
                        storage can remove it — download backups regularly.
                    </p>
                </div>
                <span className="privacy-status">
                    <span aria-hidden="true" />
                    Local only
                </span>
            </section>

            <section className="ledger-counts" aria-label="Ledger totals">
                <CountItem label="Spools" value={spools.length} />
                <CountItem label="Print records" value={prints.length} />
                <CountItem label="Adjustments" value={adjustments.length} />
            </section>

            <div className="data-actions">
                <section className="backup-card backup-card--download">
                    <div className="backup-card-head">
                        <span className="backup-icon" aria-hidden="true">
                            <IconDownload size={23} />
                        </span>
                        <span className="backup-format">JSON export</span>
                    </div>
                    <div className="backup-copy">
                        <h2>Download a backup</h2>
                        <p>
                            Export spools, prints, and adjustments as one
                            versioned JSON file.
                        </p>
                    </div>
                    <ul className="backup-features">
                        <li>
                            <IconCheck size={15} aria-hidden="true" />
                            Includes archived spools and full history
                        </li>
                        <li>
                            <IconCheck size={15} aria-hidden="true" />
                            Anyone with this file can read your workshop data.
                        </li>
                    </ul>
                    <Button
                        className="backup-download-button"
                        leftSection={<IconDownload size={17} />}
                        onClick={() => void exportData()}
                    >
                        Download JSON backup
                    </Button>
                </section>

                <section className="backup-card backup-card--restore">
                    <div className="backup-card-head">
                        <span className="backup-icon" aria-hidden="true">
                            <IconUpload size={23} />
                        </span>
                        <span className="backup-format">From a backup</span>
                    </div>
                    <div className="backup-copy">
                        <h2>Restore from backup</h2>
                        <p>
                            Select a Spoolbook JSON file. It is validated before
                            anything changes.
                        </p>
                    </div>
                    <div className="restore-controls">
                        <FileButton
                            onChange={(file) => void selectFile(file)}
                            accept="application/json,.json"
                        >
                            {(props) => (
                                <Button
                                    className="backup-file-button"
                                    variant="default"
                                    leftSection={<IconUpload size={17} />}
                                    {...props}
                                >
                                    Choose backup file
                                </Button>
                            )}
                        </FileButton>
                        <span className="file-type-hint">.json files only</span>
                    </div>
                    {preview ? (
                        <div className="backup-preview">
                            <span
                                className="backup-preview-icon"
                                aria-hidden="true"
                            >
                                <IconFileCheck size={21} />
                            </span>
                            <div className="backup-preview-copy">
                                <strong>{fileName}</strong>
                                <span>
                                    {countLabel(
                                        preview.spools.length,
                                        "spool",
                                    )}{" "}
                                    ·{" "}
                                    {countLabel(
                                        preview.prints.length,
                                        "print",
                                    )}{" "}
                                    ·{" "}
                                    {countLabel(
                                        preview.adjustments.length,
                                        "adjustment",
                                    )}
                                </span>
                                <span>
                                    Exported{" "}
                                    {formatDateTime(preview.exportedAt)}
                                </span>
                            </div>
                        </div>
                    ) : null}
                    <Button
                        className="backup-restore-button"
                        disabled={!preview}
                        onClick={restore}
                    >
                        {preview
                            ? "Preview complete — restore data"
                            : "Select a file to preview"}
                    </Button>
                </section>
            </div>
        </div>
    );
}

function CountItem({ label, value }: { label: string; value: number }) {
    return (
        <div className="ledger-count">
            <span className="ledger-count-label">{label}</span>
            <strong>{value.toLocaleString()}</strong>
        </div>
    );
}
