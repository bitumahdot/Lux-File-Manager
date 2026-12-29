import 'package:material_ui/material_ui.dart';
import 'package:lux_file_manager/animations/lux_motion.dart';
import 'package:lux_file_manager/core/app_controller.dart';
import 'package:lux_file_manager/core/models.dart';
import 'package:lux_file_manager/features/tools/tools_screen.dart';
import 'package:lux_file_manager/services/native_bridge.dart';
import 'package:lux_file_manager/theme/lux_theme.dart';
import 'package:lux_file_manager/widgets/file_widgets.dart';
import 'package:lux_file_manager/widgets/lux_primitives.dart';

class CategoriesScreen extends StatelessWidget {
  const CategoriesScreen({super.key, required this.app, required this.onOpenFolder});
  final LuxAppController app;
  final ValueChanged<String> onOpenFolder;

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final tiles = [
      ('Images', 'IMAGES', Icons.image_outlined, c.amber),
      ('Videos', 'VIDEOS', Icons.videocam_outlined, c.plum),
      ('Audio', 'AUDIO', Icons.graphic_eq_rounded, c.berry),
      ('Documents', 'DOCUMENTS', Icons.description_outlined, c.accent),
      ('Downloads', 'DOWNLOADS', Icons.download_rounded, c.emerald),
      ('APKs', 'APKS', Icons.android_rounded, c.teal),
      ('Archives', 'ARCHIVES', Icons.folder_zip_outlined, c.slate),
      ('Favorites', 'FAVORITES', Icons.star_outline_rounded, c.amber),
      ('Trash', 'TRASH', Icons.delete_outline_rounded, c.danger),
    ];

    return ListView(
      padding: const EdgeInsets.fromLTRB(18, 16, 18, 118),
      children: [
        Text('Library', style: Theme.of(context).textTheme.displaySmall),
        Text('Organized automatically by media & file type', style: TextStyle(fontSize: 12, color: c.inkSecondary)),
        const SizedBox(height: 18),
        GridView.builder(
          shrinkWrap: true,
          physics: const NeverScrollableScrollPhysics(),
          gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
            crossAxisCount: 2,
            mainAxisSpacing: 12,
            crossAxisSpacing: 12,
            mainAxisExtent: 118,
          ),
          itemCount: tiles.length,
          itemBuilder: (context, i) {
            final (title, key, icon, tint) = tiles[i];
            return LuxCard(
              radius: 22,
              padding: const EdgeInsets.all(18),
              onTap: () {
                if (key == 'TRASH') {
                  Navigator.of(context).push(LuxMotion.pushRoute(TrashPage(app: app), reduceMotion: app.reduceMotion));
                } else {
                  Navigator.of(context).push(
                    LuxMotion.pushRoute(CategoryDetailPage(title: title, category: key, app: app, onOpenFolder: onOpenFolder), reduceMotion: app.reduceMotion),
                  );
                }
              },
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Container(
                    width: 40,
                    height: 40,
                    decoration: BoxDecoration(color: tint.withValues(alpha: 0.11), borderRadius: BorderRadius.circular(12)),
                    child: Icon(icon, size: 21, color: tint),
                  ),
                  Text(title, style: Theme.of(context).textTheme.titleMedium),
                ],
              ),
            );
          },
        ),
      ],
    );
  }
}

class CategoryDetailPage extends StatefulWidget {
  const CategoryDetailPage({super.key, required this.title, required this.category, required this.app, required this.onOpenFolder});
  final String title;
  final String category;
  final LuxAppController app;
  final ValueChanged<String> onOpenFolder;

  @override
  State<CategoryDetailPage> createState() => _CategoryDetailPageState();
}

class _CategoryDetailPageState extends State<CategoryDetailPage> {
  final TextEditingController _search = TextEditingController();
  List<LuxFile> _items = [];
  bool _loading = true;
  bool _grid = false;

  @override
  void initState() {
    super.initState();
    _grid = widget.category == 'IMAGES' || widget.category == 'VIDEOS';
    _load();
  }

  @override
  void dispose() { _search.dispose(); super.dispose(); }

  Future<void> _load() async {
    setState(() => _loading = true);
    final raw = await NativeBridge.instance.invoke<List<Object?>>('getFilesByCategory', {'category': widget.category});
    if (mounted) {
      setState(() {
        _items = (raw ?? []).map((e) => LuxFile.fromMap(e as Map)).toList();
        _loading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = LuxTheme.of(context);
    final q = _search.text.trim().toLowerCase();
    final filtered = q.isEmpty ? _items : _items.where((f) => f.name.toLowerCase().contains(q)).toList();
    return Scaffold(
      backgroundColor: c.canvas,
      body: SafeArea(
        child: Column(
          children: [
            LuxTopBar(
              title: widget.title,
              subtitle: '${filtered.length} items',
              onBack: () => Navigator.pop(context),
              actions: [
                LuxCircleButton(
                  icon: _grid ? Icons.view_list_rounded : Icons.grid_view_rounded,
                  tooltip: 'Switch layout',
                  onTap: () => setState(() => _grid = !_grid),
                ),
              ],
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(18, 0, 18, 10),
              child: LuxSearchBar(controller: _search, hint: 'Search ${widget.title.toLowerCase()}', onChanged: (_) => setState(() {})),
            ),
            Expanded(
              child: _loading
                  ? const LuxSkeletonList(rows: 7)
                  : filtered.isEmpty
                      ? LuxEmptyState(icon: Icons.folder_open_rounded, title: 'No ${widget.title.toLowerCase()}', subtitle: 'Files appear here once indexed.')
                      : _grid
                          ? GridView.builder(
                              padding: const EdgeInsets.fromLTRB(18, 4, 18, 28),
                              gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(crossAxisCount: 2, mainAxisSpacing: 10, crossAxisSpacing: 10, childAspectRatio: 0.88),
                              itemCount: filtered.length,
                              itemBuilder: (ctx, i) {
                                final f = filtered[i];
                                return FileGridTile(file: f, onTap: () => openLuxFile(context, f, widget.app));
                              },
                            )
                          : ListView(
                              padding: const EdgeInsets.fromLTRB(18, 4, 18, 28),
                              children: [
                                LuxCard(
                                  radius: 22,
                                  child: Column(
                                    children: List.generate(filtered.length, (i) {
                                      final f = filtered[i];
                                      return Column(
                                        children: [
                                          FileListTile(
                                            file: f,
                                            compact: widget.app.compactMode,
                                            onTap: () => f.isDirectory ? widget.onOpenFolder(f.path) : openLuxFile(context, f, widget.app),
                                            onMore: () => showFileActionSheet(context: context, file: f, app: widget.app, onChanged: _load, onOpenFolder: (p) { Navigator.pop(context); widget.onOpenFolder(p); }),
                                          ),
                                          if (i < filtered.length - 1) Divider(height: 1, indent: 70, endIndent: 16, color: c.hairline),
                                        ],
                                      );
                                    }),
                                  ),
                                ),
                              ],
                            ),
            ),
          ],
        ),
      ),
    );
  }
}
