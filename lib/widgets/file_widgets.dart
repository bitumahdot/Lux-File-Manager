import 'dart:io';
import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/animations/lux_motion.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/features/viewers/viewers_screen.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

(IconData, Color) fileVisual(LuxFile f, LuxColors c) {
  if (f.isDirectory) return (Icons.folder_rounded, c.cobalt);
  if (f.isImage) return (Icons.image_outlined, c.amber);
  if (f.isVideo) return (Icons.videocam_outlined, c.plum);
  if (f.isAudio) return (Icons.graphic_eq_rounded, c.berry);
  if (f.isPdf) return (Icons.picture_as_pdf_outlined, c.danger);
  if (f.isArchive) return (Icons.folder_zip_outlined, c.slate);
  if (f.extension == 'apk') return (Icons.android_rounded, c.teal);
  if (const {'xlsx', 'xls', 'csv', 'tsv'}.contains(f.extension)) return (Icons.table_chart_outlined, c.emerald);
  if (const {'json', 'xml', 'html', 'htm', 'sql', 'db', 'sqlite'}.contains(f.extension)) return (Icons.code_rounded, c.plum);
  return (Icons.description_outlined, c.accent);
}

class FileBadge extends StatelessWidget {
  const FileBadge({super.key, required this.file, this.size = 44});
  final LuxFile file;
  final double size;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final (icon, tint) = fileVisual(file, c);
    final showImg = file.isImage && !file.isSafUri && file.path.isNotEmpty;
    return ClipRRect(
      borderRadius: BorderRadius.circular(12),
      child: Container(
        width: size,
        height: size,
        color: tint.withValues(alpha: 0.11),
        alignment: Alignment.center,
        child: showImg
            ? Image.file(
                File(file.path),
                width: size,
                height: size,
                fit: BoxFit.cover,
                cacheWidth: (size * 2.5).round(),
                errorBuilder: (ctx, err, stack) => Icon(icon, size: size * 0.5, color: tint),
              )
            : Icon(icon, size: size * 0.5, color: tint),
      ),
    );
  }
}

class FileListTile extends StatelessWidget {
  const FileListTile({
    super.key,
    required this.file,
    required this.onTap,
    this.onLongPress,
    this.onMore,
    this.selected = false,
    this.selectionMode = false,
    this.compact = false,
  });

  final LuxFile file;
  final VoidCallback onTap;
  final VoidCallback? onLongPress;
  final VoidCallback? onMore;
  final bool selected;
  final bool selectionMode;
  final bool compact;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final meta = file.isDirectory
        ? '${file.childCount} ${file.childCount == 1 ? 'item' : 'items'}  ·  ${LuxFormat.relativeDate(file.lastModifiedMillis)}'
        : '${LuxFormat.bytes(file.sizeBytes)}  ·  ${LuxFormat.relativeDate(file.lastModifiedMillis)}';

    return LuxPressable(
      onTap: onTap,
      onLongPress: onLongPress,
      pressedScale: 0.986,
      child: Container(
        color: selected ? c.accentSoft : Colors.transparent,
        padding: EdgeInsets.symmetric(horizontal: 14, vertical: compact ? 8 : 11),
        child: Row(
          children: [
            if (selectionMode) ...[
              Icon(
                selected ? Icons.check_circle_rounded : Icons.radio_button_unchecked_rounded,
                size: 22,
                color: selected ? c.accent : c.inkTertiary,
              ),
              const SizedBox(width: 10),
            ],
            FileBadge(file: file, size: compact ? 38 : 44),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Flexible(
                        child: Text(
                          file.name,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(
                            fontSize: 15,
                            fontWeight: FontWeight.w500,
                            color: file.isHidden ? c.inkSecondary : c.inkPrimary,
                          ),
                        ),
                      ),
                      if (file.isFavorite) ...[
                        const SizedBox(width: 5),
                        Icon(Icons.star_rounded, size: 13, color: c.amber),
                      ],
                    ],
                  ),
                  const SizedBox(height: 2),
                  Text(meta, maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 12, color: c.inkSecondary)),
                ],
              ),
            ),
            if (!selectionMode && onMore != null)
              IconButton(
                onPressed: onMore,
                icon: Icon(Icons.more_horiz_rounded, size: 20, color: c.inkTertiary),
                visualDensity: VisualDensity.compact,
                tooltip: 'Options',
              ),
            if (!selectionMode && file.isDirectory)
              Icon(Icons.chevron_right_rounded, size: 18, color: c.inkTertiary),
          ],
        ),
      ),
    );
  }
}

class FileGridTile extends StatelessWidget {
  const FileGridTile({
    super.key,
    required this.file,
    required this.onTap,
    this.onLongPress,
    this.selected = false,
    this.selectionMode = false,
  });

  final LuxFile file;
  final VoidCallback onTap;
  final VoidCallback? onLongPress;
  final bool selected;
  final bool selectionMode;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final (icon, tint) = fileVisual(file, c);
    final showImg = file.isImage && !file.isSafUri && file.path.isNotEmpty;
    return LuxPressable(
      onTap: onTap,
      onLongPress: onLongPress,
      pressedScale: 0.96,
      child: Container(
        padding: const EdgeInsets.all(10),
        decoration: BoxDecoration(
          color: selected ? c.accentSoft : c.surface,
          borderRadius: BorderRadius.circular(18),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              child: ClipRRect(
                borderRadius: BorderRadius.circular(13),
                child: Container(
                  width: double.infinity,
                  color: tint.withValues(alpha: 0.10),
                  child: Stack(
                    fit: StackFit.expand,
                    children: [
                      if (showImg)
                        Image.file(
                          File(file.path),
                          fit: BoxFit.cover,
                          cacheWidth: 260,
                          errorBuilder: (ctx, err, stack) => Icon(icon, size: 32, color: tint),
                        )
                      else
                        Center(child: Icon(icon, size: 34, color: tint)),
                      if (selectionMode)
                        Positioned(
                          top: 6,
                          right: 6,
                          child: Icon(
                            selected ? Icons.check_circle_rounded : Icons.radio_button_unchecked_rounded,
                            size: 21,
                            color: selected ? c.accent : Colors.white,
                          ),
                        ),
                    ],
                  ),
                ),
              ),
            ),
            const SizedBox(height: 8),
            Text(file.name, maxLines: 1, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 13.5, fontWeight: FontWeight.w500, color: c.inkPrimary)),
            Text(file.isDirectory ? '${file.childCount} items' : LuxFormat.bytes(file.sizeBytes), style: TextStyle(fontSize: 11.5, color: c.inkSecondary)),
          ],
        ),
      ),
    );
  }
}

Future<void> openLuxFile(BuildContext context, LuxFile file, LuxAppController app) async {
  if (file.isSafUri) {
    await NativeBridge.instance.invoke('openWith', {'path': file.path});
    return;
  }
  if (file.isVideo) {
    await NativeBridge.instance.invoke('openVideoPlayer', {'path': file.path, 'title': file.name});
    return;
  }
  if (file.isAudio) {
    await app.playAudio(file.path, file.name);
    if (context.mounted) showLuxToast(context, 'Playing ${file.name}');
    return;
  }
  if (file.isImage) {
    await Navigator.of(context).push(LuxMotion.modalRoute(ImageViewerPage(file: file), reduceMotion: app.reduceMotion));
    return;
  }
  if (file.isPdf) {
    await Navigator.of(context).push(LuxMotion.pushRoute(PdfViewerPage(file: file), reduceMotion: app.reduceMotion));
    return;
  }
  if (file.isArchive) {
    await Navigator.of(context).push(LuxMotion.pushRoute(ArchiveViewerPage(file: file), reduceMotion: app.reduceMotion));
    return;
  }
  await Navigator.of(context).push(LuxMotion.pushRoute(DocumentViewerPage(file: file), reduceMotion: app.reduceMotion));
}

Future<void> showFileActionSheet({
  required BuildContext context,
  required LuxFile file,
  required LuxAppController app,
  VoidCallback? onChanged,
  VoidCallback? onRename,
  VoidCallback? onStageCopy,
  VoidCallback? onStageMove,
  VoidCallback? onCompress,
  VoidCallback? onShowDetails,
  void Function(String path)? onOpenFolder,
}) async {
  final c = LuxTheme.of(context);
  await showModalBottomSheet<void>(
    context: context,
    backgroundColor: c.surface,
    shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(28))),
    builder: (ctx) => SafeArea(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 10, 16, 18),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(width: 36, height: 4, decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(2))),
            const SizedBox(height: 14),
            Row(
              children: [
                FileBadge(file: file, size: 44),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(file.name, maxLines: 1, overflow: TextOverflow.ellipsis, style: Theme.of(ctx).textTheme.titleMedium),
                      Text(
                        '${file.isDirectory ? 'Folder' : LuxFormat.bytes(file.sizeBytes)}  ·  ${LuxFormat.relativeDate(file.lastModifiedMillis)}',
                        style: TextStyle(fontSize: 12, color: c.inkSecondary),
                      ),
                    ],
                  ),
                ),
              ],
            ),
            const SizedBox(height: 12),
            Divider(color: c.hairline, height: 1),
            const SizedBox(height: 4),
            if (!file.isDirectory) ...[
              _SheetBtn(Icons.open_in_new_rounded, 'Open With...', c.inkPrimary, () async {
                Navigator.pop(ctx);
                final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('openWith', {'path': file.path});
                if (res != null && res['ok'] == false && context.mounted) showLuxToast(context, res['error'] as String? ?? 'Error');
              }),
              _SheetBtn(Icons.ios_share_rounded, 'Share', c.inkPrimary, () async {
                Navigator.pop(ctx);
                await NativeBridge.instance.invoke('shareFiles', {'paths': [file.path]});
              }),
            ],
            _SheetBtn(
              file.isFavorite ? Icons.star_rounded : Icons.star_outline_rounded,
              file.isFavorite ? 'Remove from Favorites' : 'Add to Favorites',
              file.isFavorite ? c.amber : c.inkPrimary,
              () async {
                Navigator.pop(ctx);
                final fav = await NativeBridge.instance.invoke<bool>('toggleFavorite', {'item': file.toMap()});
                onChanged?.call();
                if (context.mounted) showLuxToast(context, fav == true ? 'Added to Favorites' : 'Removed from Favorites');
              },
            ),
            if (onRename != null) _SheetBtn(Icons.edit_outlined, 'Rename', c.inkPrimary, () { Navigator.pop(ctx); onRename(); }),
            if (onStageCopy != null) _SheetBtn(Icons.copy_outlined, 'Copy', c.inkPrimary, () { Navigator.pop(ctx); onStageCopy(); }),
            if (onStageMove != null) _SheetBtn(Icons.drive_file_move_outlined, 'Move', c.inkPrimary, () { Navigator.pop(ctx); onStageMove(); }),
            if (onCompress != null && !file.isSafUri) _SheetBtn(Icons.folder_zip_outlined, 'Compress...', c.inkPrimary, () { Navigator.pop(ctx); onCompress(); }),
            if (onOpenFolder != null && file.parentPath.isNotEmpty && !file.isSafUri)
              _SheetBtn(Icons.folder_open_outlined, 'Show in Folder', c.inkPrimary, () { Navigator.pop(ctx); onOpenFolder(file.parentPath); }),
            if (onShowDetails != null) _SheetBtn(Icons.info_outline_rounded, 'Details & SHA-256', c.inkPrimary, () { Navigator.pop(ctx); onShowDetails(); }),
            Divider(color: c.hairline, height: 8),
            _SheetBtn(Icons.delete_outline_rounded, 'Move to Trash', c.danger, () async {
              Navigator.pop(ctx);
              final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('moveToTrash', {'paths': [file.path]});
              onChanged?.call();
              if (context.mounted) {
                showLuxToast(context, res != null && res['ok'] == true ? 'Moved to Trash' : (res?['error'] as String? ?? 'Delete failed'));
              }
            }),
          ],
        ),
      ),
    ),
  );
}

class _SheetBtn extends StatelessWidget {
  const _SheetBtn(this.icon, this.label, this.color, this.onTap);
  final IconData icon;
  final String label;
  final Color color;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(12),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 12),
        child: Row(
          children: [
            Icon(icon, size: 20, color: color),
            const SizedBox(width: 14),
            Text(label, style: TextStyle(fontSize: 15, fontWeight: FontWeight.w500, color: color)),
          ],
        ),
      ),
    );
  }
}
