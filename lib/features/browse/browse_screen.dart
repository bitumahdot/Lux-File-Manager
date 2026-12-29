import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/animations/lux_motion.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/features/shizuku/shizuku_screen.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/file_widgets.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class BrowseScreen extends StatefulWidget {
  const BrowseScreen({super.key, required this.app, this.jumpPath, this.jumpToken = 0});
  final LuxAppController app;
  final String? jumpPath;
  final int jumpToken;

  @override
  State<BrowseScreen> createState() => _BrowseScreenState();
}

class _BrowseScreenState extends State<BrowseScreen> {
  final TextEditingController _searchCtrl = TextEditingController();
  String _currentPath = '/storage/emulated/0';
  final List<String> _history = [];
  List<LuxVolume> _volumes = [];
  List<LuxFile> _items = [];
  List<LuxFile>? _searchResults;
  final Set<String> _selected = {};
  List<LuxFile> _clipboard = [];
  bool _clipboardIsMove = false;

  bool _loading = true;
  bool _searchOpen = false;
  bool _gridMode = false;
  bool _restricted = false;
  String? _error;
  FileSortBy _sortBy = FileSortBy.name;
  bool _sortAsc = true;

  @override
  void initState() {
    super.initState();
    _gridMode = widget.app.defaultGridView;
    _init();
  }

  @override
  void didUpdateWidget(covariant BrowseScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.jumpToken != oldWidget.jumpToken && widget.jumpPath != null && widget.jumpPath!.isNotEmpty) {
      _openDir(widget.jumpPath!, pushHistory: true);
    }
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _init() async {
    try {
      final vols = await NativeBridge.instance.invoke<List<Object?>>('getVolumes');
      if (vols != null) {
        _volumes = vols.map((e) => LuxVolume.fromMap(e as Map)).toList();
      }
    } catch (_) {}
    await _openDir(widget.jumpPath ?? _currentPath, pushHistory: false);
  }

  Future<void> _openDir(String path, {bool pushHistory = true}) async {
    setState(() {
      _loading = true;
      _error = null;
      _restricted = false;
      _selected.clear();
      _searchResults = null;
      if (pushHistory && _currentPath != path) _history.add(_currentPath);
      _currentPath = path;
    });
    try {
      final raw = await NativeBridge.instance.invoke<Map<Object?, Object?>>('listDirectory', {
        'path': path,
        'showHidden': widget.app.showHidden,
      });
      if (!mounted) return;
      if (raw == null || raw['ok'] == false) {
        setState(() {
          _loading = false;
          _items = [];
          _restricted = (raw?['restricted'] as bool?) ?? false;
          _error = (raw?['error'] as String?) ?? 'Cannot read directory.';
        });
        return;
      }
      final list = ((raw['items'] as List?) ?? []).map((e) => LuxFile.fromMap(e as Map)).toList();
      setState(() {
        _loading = false;
        _items = list;
      });
    } catch (e) {
      if (mounted) setState(() { _loading = false; _error = e.toString().replaceFirst('Exception: ', ''); });
    }
  }

  void _goBack() {
    if (_selected.isNotEmpty) { setState(_selected.clear); return; }
    if (_history.isNotEmpty) {
      final prev = _history.removeLast();
      _openDir(prev, pushHistory: false);
    } else if (_currentPath != '/storage/emulated/0' && !_currentPath.startsWith('content://')) {
      final parent = _currentPath.substring(0, _currentPath.lastIndexOf('/'));
      _openDir(parent.isEmpty ? '/' : parent, pushHistory: false);
    }
  }

  Future<void> _runSearch(String query) async {
    if (query.trim().isEmpty) { setState(() => _searchResults = null); return; }
    try {
      final raw = await NativeBridge.instance.invoke<List<Object?>>('searchFiles', {
        'rootPath': _currentPath,
        'query': query,
        'showHidden': widget.app.showHidden,
      });
      if (!mounted) return;
      setState(() => _searchResults = (raw ?? []).map((e) => LuxFile.fromMap(e as Map)).toList());
    } catch (_) {}
  }

  Future<void> _createFolder() async {
    final ctrl = TextEditingController();
    final name = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('New Folder'),
        content: TextField(controller: ctrl, autofocus: true, decoration: const InputDecoration(hintText: 'Folder name')),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(ctx, ctrl.text), child: const Text('Create')),
        ],
      ),
    );
    if (name == null || name.trim().isEmpty) return;
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('createFolder', {'parentPath': _currentPath, 'name': name});
    if (mounted) {
      showLuxToast(context, res != null && res['ok'] == true ? 'Folder created' : (res?['error'] as String? ?? 'Failed'));
      _openDir(_currentPath, pushHistory: false);
    }
  }

  Future<void> _rename(LuxFile file) async {
    final ctrl = TextEditingController(text: file.name);
    final next = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Rename'),
        content: TextField(controller: ctrl, autofocus: true),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(ctx, ctrl.text), child: const Text('Save')),
        ],
      ),
    );
    if (next == null || next.trim().isEmpty || next == file.name) return;
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('renameItem', {'path': file.path, 'newName': next});
    if (mounted) {
      showLuxToast(context, res != null && res['ok'] == true ? 'Renamed' : (res?['error'] as String? ?? 'Rename failed'));
      _openDir(_currentPath, pushHistory: false);
    }
  }

  Future<void> _paste() async {
    if (_clipboard.isEmpty) return;
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('copyOrMove', {
      'paths': _clipboard.map((f) => f.path).toList(),
      'destDir': _currentPath,
      'isMove': _clipboardIsMove,
    });
    if (mounted) {
      if (res != null && res['ok'] == true) {
        showLuxToast(context, '${res['count']} item(s) ${_clipboardIsMove ? 'moved' : 'copied'}');
        setState(() => _clipboard = []);
        _openDir(_currentPath, pushHistory: false);
      } else {
        showLuxToast(context, (res?['error'] as String?) ?? 'Paste failed');
      }
    }
  }

  Future<void> _showDetails(LuxFile file) async {
    final c = LuxTheme.of(context);
    String? hashText;
    await showModalBottomSheet<void>(
      context: context,
      backgroundColor: c.surface,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(28))),
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setModal) => SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(22, 16, 22, 24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Details', style: Theme.of(ctx).textTheme.titleLarge),
                const SizedBox(height: 12),
                Text('Name: ${file.name}', style: const TextStyle(fontSize: 13.5)),
                Text('Path: ${file.path}', style: TextStyle(fontSize: 12.5, color: c.inkSecondary)),
                Text('Size: ${LuxFormat.bytes(file.sizeBytes)} (${file.sizeBytes} B)', style: const TextStyle(fontSize: 13.5)),
                Text('Modified: ${LuxFormat.relativeDate(file.lastModifiedMillis)}', style: const TextStyle(fontSize: 13.5)),
                if (!file.isDirectory && !file.isSafUri) ...[
                  const SizedBox(height: 12),
                  if (hashText != null)
                    Container(
                      padding: const EdgeInsets.all(10),
                      decoration: BoxDecoration(color: c.surfaceMuted, borderRadius: BorderRadius.circular(12)),
                      child: SelectableText(hashText!, style: const TextStyle(fontFamily: 'monospace', fontSize: 11.5)),
                    )
                  else
                    FilledButton(
                      onPressed: () async {
                        final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('computeHash', {'path': file.path, 'algorithm': 'SHA-256'});
                        if (res != null && res['ok'] == true) {
                          setModal(() => hashText = res['hexDigest'] as String?);
                        }
                      },
                      child: const Text('Compute SHA-256'),
                    ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }

  Future<void> _compress(List<LuxFile> targets) async {
    if (targets.isEmpty) return;
    final ctrl = TextEditingController(text: targets.length == 1 ? targets.first.name.split('.').first : 'Archive');
    var fmt = 'ZIP';
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setD) => AlertDialog(
          title: Text('Compress ${targets.length} item(s)'),
          content: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(controller: ctrl, decoration: const InputDecoration(labelText: 'Archive name')),
              const SizedBox(height: 12),
              Row(
                mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                children: ['ZIP', '7Z', 'TAR.GZ'].map((f) => ChoiceChip(label: Text(f), selected: fmt == f, onSelected: (_) => setD(() => fmt = f))).toList(),
              ),
            ],
          ),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancel')),
            FilledButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Create')),
          ],
        ),
      ),
    );
    if (ok != true) return;
    final ext = fmt.toLowerCase();
    final outPath = '$_currentPath/${ctrl.text.trim().isEmpty ? 'Archive' : ctrl.text.trim()}.$ext';
    final res = await NativeBridge.instance.invoke<Map<Object?, Object?>>('compressFiles', {
      'paths': targets.map((f) => f.path).toList(),
      'outputPath': outPath,
      'format': fmt,
    });
    if (mounted) {
      showLuxToast(context, res != null && res['ok'] == true ? 'Archive created' : (res?['error'] as String? ?? 'Failed'));
      setState(_selected.clear);
      _openDir(_currentPath, pushHistory: false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final displayed = LuxFormat.sortFiles(_searchResults ?? _items, _sortBy, _sortAsc);
    final canGoBack = _selected.isNotEmpty || _history.isNotEmpty || _currentPath != '/storage/emulated/0';
    final folderName = _currentPath.startsWith('content://')
        ? 'External Drive'
        : _currentPath.split('/').where((s) => s.isNotEmpty).lastOrNull ?? 'Storage';

    return Column(
      children: [
        LuxTopBar(
          title: _selected.isNotEmpty ? '${_selected.length} selected' : (canGoBack ? folderName : 'Browse'),
          subtitle: _selected.isNotEmpty ? 'Batch actions' : '${displayed.length} items',
          onBack: canGoBack ? _goBack : null,
          actions: [
            if (_selected.isEmpty) ...[
              LuxCircleButton(icon: Icons.search_rounded, tooltip: 'Search', onTap: () => setState(() => _searchOpen = !_searchOpen)),
              LuxCircleButton(
                icon: _gridMode ? Icons.view_list_rounded : Icons.grid_view_rounded,
                tooltip: 'Switch view',
                onTap: () => setState(() => _gridMode = !_gridMode),
              ),
              LuxCircleButton(icon: Icons.sort_rounded, tooltip: 'Sort', onTap: _showSortSheet),
            ] else ...[
              LuxCircleButton(
                icon: Icons.select_all_rounded,
                tooltip: 'Select all',
                onTap: () => setState(() => _selected.addAll(displayed.map((e) => e.id))),
              ),
            ],
          ],
        ),

        if (_searchOpen)
          Padding(
            padding: const EdgeInsets.fromLTRB(18, 0, 18, 8),
            child: LuxSearchBar(controller: _searchCtrl, hint: 'Search files & folders', onChanged: _runSearch),
          ),

        // Volume Pills + SAF + New Folder
        SizedBox(
          height: 44,
          child: ListView(
            scrollDirection: Axis.horizontal,
            padding: const EdgeInsets.symmetric(horizontal: 18),
            children: [
              ..._volumes.map((v) => Padding(
                padding: const EdgeInsets.only(right: 8),
                child: LuxPillChip(
                  label: v.label,
                  selected: _currentPath.startsWith(v.path),
                  icon: v.type == 'SD_CARD' ? Icons.sd_storage_outlined : v.type == 'USB_OTG' ? Icons.usb_rounded : Icons.storage_rounded,
                  onTap: () => _openDir(v.path, pushHistory: true),
                ),
              )),
              LuxPillChip(
                label: 'SD / USB',
                selected: _currentPath.startsWith('content://'),
                icon: Icons.add_rounded,
                onTap: () => NativeBridge.instance.invoke('openSafPicker'),
              ),
              const SizedBox(width: 8),
              LuxPillChip(label: 'New Folder', selected: false, icon: Icons.create_new_folder_outlined, onTap: _createFolder),
              const SizedBox(width: 8),
              LuxPillChip(
                label: 'Bookmark',
                selected: false,
                icon: Icons.bookmark_add_outlined,
                onTap: () async {
                  await NativeBridge.instance.invoke('addBookmark', {'name': folderName, 'path': _currentPath});
                  if (context.mounted) showLuxToast(context, 'Bookmarked $folderName');
                },
              ),
            ],
          ),
        ),
        const SizedBox(height: 8),

        // Batch bar
        if (_selected.isNotEmpty)
          Padding(
            padding: const EdgeInsets.fromLTRB(18, 0, 18, 8),
            child: LuxCard(
              radius: 18,
              padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                children: [
                  IconButton(tooltip: 'Copy', icon: const Icon(Icons.copy_outlined), onPressed: () {
                    setState(() { _clipboard = displayed.where((f) => _selected.contains(f.id)).toList(); _clipboardIsMove = false; _selected.clear(); });
                    showLuxToast(context, 'Staged to copy');
                  }),
                  IconButton(tooltip: 'Move', icon: const Icon(Icons.drive_file_move_outlined), onPressed: () {
                    setState(() { _clipboard = displayed.where((f) => _selected.contains(f.id)).toList(); _clipboardIsMove = true; _selected.clear(); });
                    showLuxToast(context, 'Staged to move');
                  }),
                  IconButton(tooltip: 'Compress', icon: const Icon(Icons.folder_zip_outlined), onPressed: () => _compress(displayed.where((f) => _selected.contains(f.id)).toList())),
                  IconButton(tooltip: 'Share', icon: const Icon(Icons.ios_share_rounded), onPressed: () => NativeBridge.instance.invoke('shareFiles', {'paths': displayed.where((f) => _selected.contains(f.id)).map((f) => f.path).toList()})),
                  IconButton(tooltip: 'Trash', icon: Icon(Icons.delete_outline_rounded, color: c.danger), onPressed: () async {
                    final paths = displayed.where((f) => _selected.contains(f.id)).map((f) => f.path).toList();
                    await NativeBridge.instance.invoke('moveToTrash', {'paths': paths});
                    _openDir(_currentPath, pushHistory: false);
                  }),
                ],
              ),
            ),
          ),

        if (_clipboard.isNotEmpty)
          Padding(
            padding: const EdgeInsets.fromLTRB(18, 0, 18, 8),
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
              decoration: BoxDecoration(color: c.inkPrimary, borderRadius: BorderRadius.circular(24)),
              child: Row(
                children: [
                  Expanded(child: Text('${_clipboard.length} item(s) ready to ${_clipboardIsMove ? 'move' : 'copy'}', style: TextStyle(color: c.surface, fontSize: 13, fontWeight: FontWeight.w500))),
                  TextButton(onPressed: () => setState(() => _clipboard = []), child: Text('Cancel', style: TextStyle(color: c.surface.withValues(alpha: 0.75)))),
                  FilledButton(onPressed: _paste, child: const Text('Paste')),
                ],
              ),
            ),
          ),

        Expanded(
          child: _loading
              ? const LuxSkeletonList(rows: 8)
              : _error != null
                  ? LuxEmptyState(
                      icon: _restricted ? Icons.admin_panel_settings_outlined : Icons.error_outline_rounded,
                      title: _restricted ? 'Restricted Directory' : 'Unable to open folder',
                      subtitle: _error!,
                      actionLabel: _restricted ? 'Open Shizuku Manager' : 'Retry',
                      onAction: () {
                        if (_restricted) {
                          Navigator.of(context).push(LuxMotion.pushRoute(ShizukuScreen(app: widget.app), reduceMotion: widget.app.reduceMotion));
                        } else {
                          _openDir(_currentPath, pushHistory: false);
                        }
                      },
                    )
                  : displayed.isEmpty
                      ? LuxEmptyState(icon: Icons.folder_open_rounded, title: 'Empty Folder', subtitle: 'Create a folder or paste files here.', actionLabel: 'New Folder', onAction: _createFolder)
                      : AnimatedSwitcher(
                          duration: widget.app.reduceMotion ? Duration.zero : LuxMotion.tabDuration,
                          child: _gridMode
                              ? GridView.builder(
                                  key: const ValueKey('grid'),
                                  padding: const EdgeInsets.fromLTRB(18, 4, 18, 120),
                                  gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(crossAxisCount: 2, mainAxisSpacing: 10, crossAxisSpacing: 10, childAspectRatio: 0.88),
                                  itemCount: displayed.length,
                                  itemBuilder: (ctx, i) {
                                    final f = displayed[i];
                                    return FileGridTile(
                                      file: f,
                                      selected: _selected.contains(f.id),
                                      selectionMode: _selected.isNotEmpty,
                                      onTap: () => _selected.isNotEmpty ? _toggleSelect(f) : f.isDirectory ? _openDir(f.path) : openLuxFile(context, f, widget.app),
                                      onLongPress: () => _toggleSelect(f),
                                    );
                                  },
                                )
                              : ListView(
                                  key: const ValueKey('list'),
                                  padding: const EdgeInsets.fromLTRB(18, 4, 18, 120),
                                  children: [
                                    LuxCard(
                                      radius: 22,
                                      child: Column(
                                        children: List.generate(displayed.length, (i) {
                                          final f = displayed[i];
                                          return Column(
                                            children: [
                                              FileListTile(
                                                file: f,
                                                compact: widget.app.compactMode,
                                                selected: _selected.contains(f.id),
                                                selectionMode: _selected.isNotEmpty,
                                                onTap: () => _selected.isNotEmpty ? _toggleSelect(f) : f.isDirectory ? _openDir(f.path) : openLuxFile(context, f, widget.app),
                                                onLongPress: () => _toggleSelect(f),
                                                onMore: () => showFileActionSheet(
                                                  context: context,
                                                  file: f,
                                                  app: widget.app,
                                                  onChanged: () => _openDir(_currentPath, pushHistory: false),
                                                  onRename: () => _rename(f),
                                                  onStageCopy: () { setState(() { _clipboard = [f]; _clipboardIsMove = false; }); showLuxToast(context, 'Staged to copy'); },
                                                  onStageMove: () { setState(() { _clipboard = [f]; _clipboardIsMove = true; }); showLuxToast(context, 'Staged to move'); },
                                                  onCompress: () => _compress([f]),
                                                  onShowDetails: () => _showDetails(f),
                                                ),
                                              ),
                                              if (i < displayed.length - 1) Divider(height: 1, indent: 70, endIndent: 16, color: c.hairline),
                                            ],
                                          );
                                        }),
                                      ),
                                    ),
                                  ],
                                ),
                        ),
        ),
      ],
    );
  }

  void _toggleSelect(LuxFile f) {
    widget.app.hapticTick();
    setState(() {
      if (_selected.contains(f.id)) {
        _selected.remove(f.id);
      } else {
        _selected.add(f.id);
      }
    });
  }

  void _showSortSheet() {
    final c = LuxTheme.of(context);
    showModalBottomSheet<void>(
      context: context,
      backgroundColor: c.surface,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(28))),
      builder: (ctx) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 14, 20, 22),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text('Sort Items', style: Theme.of(ctx).textTheme.titleLarge),
              const SizedBox(height: 10),
              ...FileSortBy.values.map((s) => ListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(s.name[0].toUpperCase() + s.name.substring(1)),
                trailing: _sortBy == s ? Icon(Icons.check_rounded, color: c.accent) : null,
                onTap: () {
                  setState(() {
                    if (_sortBy == s) {
                      _sortAsc = !_sortAsc;
                    } else {
                      _sortBy = s;
                      _sortAsc = true;
                    }
                  });
                  Navigator.pop(ctx);
                },
              )),
            ],
          ),
        ),
      ),
    );
  }
}
