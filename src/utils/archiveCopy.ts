export function getSpoolArchiveCopy(spoolName: string, restoring: boolean) {
    return {
        title: restoring ? "Restore this spool?" : "Archive this spool?",
        message: restoring
            ? `${spoolName} will return to your active shelf and be available for new prints and stock adjustments again.`
            : `${spoolName} will leave your active shelf and be hidden from new print and stock-adjustment forms. Its full history stays available, and you can restore it anytime.`,
        confirmLabel: restoring ? "Restore spool" : "Archive spool",
        cancelLabel: "Cancel",
    };
}
