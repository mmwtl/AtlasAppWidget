package com.mmwtl.atlasappwidget;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

public final class AppPickerActivity extends ScaledActivity {
    private static final int REQUEST_ICON = 401;
    private static final int REQUEST_SHORTCUT = 402;
    private static final int REQUEST_CALL_PHONE = 403;
    private static final String STATE_PENDING_ICON_COMPONENT = "pending_icon_component";

    private final ExecutorService loader = Executors.newFixedThreadPool(2);
    private final ExecutorService importer = Executors.newSingleThreadExecutor();
    private Prefs prefs;
    private ListView listView;
    private ProgressBar progress;
    private TextView resultSummary;
    private AppAdapter adapter;
    private String pendingIconComponent;
    /**
     * In-flight icon requests fan out to every currently bound view for the same key. A
     * ListView holder can be rebound while a request is running, so deduplicating by key alone
     * is not enough: every new holder still has to subscribe to the existing request.
     *
     * This map is accessed only on the main thread. Worker completion is posted back to the main
     * thread before it removes entries or updates views.
     */
    private final Map<String, List<IconSubscriber>> iconRequests = new HashMap<>();

    private static final class IconSubscriber {
        final WeakReference<ImageView> view;

        IconSubscriber(ImageView view) {
            this.view = new WeakReference<>(view);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this).forWidget(getIntent().getIntExtra(
                android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,
                android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID));
        if (savedInstanceState != null) {
            pendingIconComponent = savedInstanceState.getString(STATE_PENDING_ICON_COMPONENT);
        }
        View content = buildContent();
        setContentView(content);
        Ui.applySystemBarInsets(content);
        loadApplications();
    }

    @Override
    protected void onDestroy() {
        iconRequests.clear();
        loader.shutdownNow();
        importer.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PENDING_ICON_COMPONENT, pendingIconComponent);
    }

    private View buildContent() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 12));
        root.setBackgroundColor(Ui.BACKGROUND);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        Button back = Ui.button(this, R.string.picker_back);
        back.setOnClickListener(view -> finish());
        toolbar.addView(back);
        TextView title = Ui.heading(this, R.string.picker_title, 24);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
        );
        titleParams.leftMargin = Ui.dp(this, 16);
        toolbar.addView(title, titleParams);
        root.addView(toolbar);

        Button addShortcut = Ui.button(this, R.string.add_shortcut);
        addShortcut.setOnClickListener(view -> chooseShortcut());
        Ui.topMargin(addShortcut, 12);
        root.addView(addShortcut);

        TextView explanation = Ui.text(this,
                R.string.picker_hint,
                14,
                Ui.TEXT_SECONDARY
        );
        explanation.setLineSpacing(0, 1.12f);
        Ui.topMargin(explanation, 12);
        root.addView(explanation);

        EditText search = new EditText(this);
        search.setHint(R.string.picker_search);
        search.setHintTextColor(Ui.TEXT_SECONDARY);
        search.setTextColor(Ui.TEXT);
        search.setSingleLine(true);
        search.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        search.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(this, 8)));
        Ui.topMargin(search, 16);
        root.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                if (adapter != null) {
                    adapter.setQuery(text.toString());
                }
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        });

        resultSummary = Ui.text(this, R.string.picker_loading, 13, Ui.TEXT_SECONDARY);
        Ui.topMargin(resultSummary, 10);
        root.addView(resultSummary);

        FrameLayout listFrame = new FrameLayout(this);
        LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
        );
        frameParams.topMargin = Ui.dp(this, 8);
        root.addView(listFrame, frameParams);

        listView = new ListView(this);
        listView.setDividerHeight(Ui.dp(this, 8));
        listView.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        listView.setSelector(android.R.color.transparent);
        listView.setClipToPadding(false);
        listView.setPadding(0, 0, 0, Ui.dp(this, 20));
        listFrame.addView(listView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        progress = new ProgressBar(this);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        listFrame.addView(progress, progressParams);
        return root;
    }

    private void loadApplications() {
        loader.execute(() -> {
            List<AppEntry> entries = AppRepository.loadLaunchableActivities(this);
            Set<String> available = new HashSet<>();
            boolean hasApplicationEntry = false;
            for (AppEntry entry : entries) {
                available.add(entry.componentKey);
                hasApplicationEntry |= !entry.isFuel() && !entry.isCarPlay();
            }
            if (hasApplicationEntry) {
                prefs.retainSelectedComponents(available);
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progress.setVisibility(View.GONE);
                adapter = new AppAdapter(entries);
                listView.setAdapter(adapter);
                adapter.refresh();
            });
        });
    }

    private void showIconOptions(AppEntry entry) {
        boolean hasCustom = prefs.customIcon(entry.componentKey) != null;
        ArrayList<String> optionList = new ArrayList<>();
        optionList.add(getString(R.string.choose_image));
        if (hasCustom) optionList.add(getString(R.string.restore_system_icon));
        if (entry.isShortcut()) optionList.add(getString(R.string.remove_shortcut));
        optionList.add(getString(R.string.cancel));
        String[] options = optionList.toArray(new String[0]);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(entry.label + " — " + entry.activityLabel)
                .setItems(options, (ignoredDialog, which) -> {
                    if (which == 0) {
                        chooseIcon(entry);
                    } else if (hasCustom && which == 1) {
                        CustomIconStore.delete(this, prefs.customIcon(entry.componentKey));
                        prefs.setCustomIcon(entry.componentKey, null);
                        IconLoader.clearComponent(entry.componentKey);
                        if (adapter != null) {
                            adapter.notifyDataSetChanged();
                        }
                    } else if (entry.isShortcut() && which == (hasCustom ? 2 : 1)) {
                        String custom = prefs.customIcon(entry.componentKey);
                        if (custom != null) CustomIconStore.delete(this, custom);
                        prefs.setCustomIcon(entry.componentKey, null);
                        IconLoader.clearComponent(entry.componentKey);
                        prefs.removeShortcut(entry.componentKey);
                        loadApplications();
                    }
                })
                .create();
        CompactDialog.show(dialog);
    }

    private void chooseIcon(AppEntry entry) {
        pendingIconComponent = entry.componentKey;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_ICON);
        } catch (android.content.ActivityNotFoundException ignored) {
            Toast.makeText(this, R.string.no_file_picker, Toast.LENGTH_LONG).show();
        }
    }

    private void chooseShortcut() {
        List<ResolveInfo> shortcuts = AppRepository.loadShortcutProviders(this);
        if (shortcuts.isEmpty()) {
            Toast.makeText(this, R.string.shortcut_create_unavailable, Toast.LENGTH_LONG).show();
            return;
        }

        PackageManager pm = getPackageManager();
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), Ui.dp(this, 16));
        int maxListHeight = Math.min(Ui.dp(this, 560), listView.getRootView().getHeight() * 2 / 3);
        ScrollView scroller = new ScrollView(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int height = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? maxListHeight
                        : Math.min(MeasureSpec.getSize(heightSpec), maxListHeight);
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
            }
        };
        scroller.addView(list);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.shortcut_picker_title)
                .setView(scroller)
                .setNegativeButton(R.string.cancel, null)
                .create();
        int iconSize = Ui.dp(this, 36);
        for (ResolveInfo shortcut : shortcuts) {
            ActivityInfo activity = shortcut.activityInfo;
            String title = shortcut.loadLabel(pm).toString();
            String app = activity.applicationInfo.loadLabel(pm).toString();
            Button row = Ui.button(this, title);
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            if (!app.equals(title)) {
                SpannableString text = new SpannableString(title + "\n" + app);
                int subtitle = title.length() + 1;
                text.setSpan(new ForegroundColorSpan(Ui.TEXT_SECONDARY), subtitle, text.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.setSpan(new RelativeSizeSpan(0.85f), subtitle, text.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                row.setText(text);
            }
            Drawable icon = shortcut.loadIcon(pm);
            icon.setBounds(0, 0, iconSize, iconSize);
            row.setCompoundDrawablesRelative(icon, null, null, null);
            row.setCompoundDrawablePadding(Ui.dp(this, 12));
            row.setOnClickListener(view -> {
                dialog.dismiss();
                createShortcut(new ComponentName(activity.packageName, activity.name));
            });
            Ui.topMargin(row, 6);
            list.addView(row);
        }
        CompactDialog.show(dialog);
    }

    private void createShortcut(ComponentName component) {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_SHORTCUT).setComponent(component);
            startActivityForResult(intent, REQUEST_SHORTCUT);
        } catch (ActivityNotFoundException | SecurityException error) {
            Toast.makeText(this, R.string.shortcut_create_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_SHORTCUT && resultCode == RESULT_OK) {
            acceptShortcut(data);
            return;
        }
        if (requestCode != REQUEST_ICON || resultCode != RESULT_OK
                || data == null || data.getData() == null || pendingIconComponent == null) {
            return;
        }
        Uri uri = data.getData();
        String component = pendingIconComponent;
        pendingIconComponent = null;
        Toast.makeText(this, R.string.icon_importing, Toast.LENGTH_SHORT).show();
        importer.execute(() -> {
            try {
                String previous = prefs.customIcon(component);
                String stored = CustomIconStore.importIcon(
                        getApplicationContext(),
                        uri,
                        component
                );
                prefs.setCustomIcon(component, stored);
                if (!stored.equals(previous)) {
                    CustomIconStore.delete(getApplicationContext(), previous);
                }
                IconLoader.clearComponent(component);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, R.string.icon_saved, Toast.LENGTH_SHORT).show();
                        if (adapter != null) {
                            adapter.notifyDataSetChanged();
                        }
                    }
                });
            } catch (IOException | SecurityException error) {
                AppLog.warn("Custom icon import failed for " + component, error);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this,
                                R.string.icon_save_failed,
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    @SuppressWarnings("deprecation")
    private void acceptShortcut(Intent result) {
        if (result == null) return;
        Intent nested = result.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT);
        String title = result.getStringExtra(Intent.EXTRA_SHORTCUT_NAME);
        try {
            Intent safe = ShortcutSpec.sanitize(nested);
            ActivityInfo info = AppRepository.shortcutTarget(getPackageManager(), safe);
            if (info == null) {
                throw new SecurityException("Shortcut target is not exported and enabled");
            }
            ShortcutSpec shortcut = ShortcutSpec.create(title, safe,
                    new ComponentName(info.packageName, info.name));
            prefs.saveShortcut(shortcut);
            saveShortcutIcon(result, shortcut, info.applicationInfo.loadIcon(getPackageManager()));
            prefs.setComponentSelected(shortcut.key, true);
            Toast.makeText(this, R.string.shortcut_saved, Toast.LENGTH_SHORT).show();
            if (ShortcutSpec.isDirectCall(safe)
                    && checkSelfPermission(Manifest.permission.CALL_PHONE)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {Manifest.permission.CALL_PHONE},
                        REQUEST_CALL_PHONE);
            }
            loadApplications();
        } catch (Exception error) {
            AppLog.warn("Rejected legacy shortcut result", error);
            Toast.makeText(this, R.string.shortcut_invalid, Toast.LENGTH_LONG).show();
        }
    }

    @SuppressWarnings("deprecation")
    private void saveShortcutIcon(Intent result, ShortcutSpec shortcut, Drawable applicationIcon) {
        String componentKey = shortcut.key;
        String previous = prefs.customIcon(componentKey);
        try {
            Bitmap bitmap = ShortcutIconComposer.createGsplitPreset(
                    getApplicationContext(), shortcut.title, shortcut.targetComponent);
            boolean ownsBitmap = bitmap != null;
            if (bitmap == null) {
                bitmap = result.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON);
            }
            Intent.ShortcutIconResource resource = result.getParcelableExtra(
                    Intent.EXTRA_SHORTCUT_ICON_RESOURCE);
            String stored;
            try {
                if (bitmap != null) {
                    stored = CustomIconStore.importIcon(
                            getApplicationContext(), bitmap, componentKey);
                } else if (resource != null) {
                    try {
                        stored = CustomIconStore.importIcon(
                                getApplicationContext(), resource, componentKey);
                    } catch (IOException invalidProviderIcon) {
                        AppLog.warn("Cannot import provider shortcut icon; using application icon",
                                invalidProviderIcon);
                        stored = CustomIconStore.importIcon(
                                getApplicationContext(), applicationIcon, componentKey);
                    }
                } else {
                    stored = CustomIconStore.importIcon(
                            getApplicationContext(), applicationIcon, componentKey);
                }
            } finally {
                if (ownsBitmap) bitmap.recycle();
            }
            prefs.setCustomIcon(componentKey, stored);
            if (!stored.equals(previous)) {
                CustomIconStore.delete(getApplicationContext(), previous);
            }
            IconLoader.clearComponent(componentKey);
        } catch (Exception error) {
            // The shortcut itself remains usable when a provider supplies an invalid icon.
            AppLog.warn("Cannot import legacy shortcut icon", error);
        }
    }

    private final class AppAdapter extends BaseAdapter {
        private final List<AppEntry> all;
        private final List<AppEntry> visible = new ArrayList<>();
        private String query = "";

        AppAdapter(List<AppEntry> entries) {
            all = new ArrayList<>(entries);
        }

        void setQuery(String value) {
            query = value == null ? "" : value.trim().toLowerCase(Locale.getDefault());
            refresh();
        }

        void refresh() {
            List<String> selected = prefs.selectedComponents();
            Map<String, Integer> positions = new HashMap<>();
            for (int index = 0; index < selected.size(); index++) {
                positions.put(selected.get(index), index);
            }
            all.sort((left, right) -> {
                Integer leftIndex = positions.get(left.componentKey);
                Integer rightIndex = positions.get(right.componentKey);
                if (leftIndex != null && rightIndex != null) {
                    return Integer.compare(leftIndex, rightIndex);
                }
                if (leftIndex != null) {
                    return -1;
                }
                if (rightIndex != null) {
                    return 1;
                }
                if (left.isFuel() != right.isFuel()) {
                    return left.isFuel() ? -1 : 1;
                }
                int label = left.label.compareToIgnoreCase(right.label);
                return label != 0 ? label : left.activityLabel.compareToIgnoreCase(right.activityLabel);
            });

            visible.clear();
            for (AppEntry entry : all) {
                if (query.isEmpty() || entry.searchText.contains(query)) {
                    visible.add(entry);
                }
            }
            resultSummary.setText(getString(
                    R.string.picker_summary,
                    visible.size(),
                    all.size(),
                    selected.size()
            ));
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return visible.size();
        }

        @Override
        public AppEntry getItem(int position) {
            return visible.get(position);
        }

        @Override
        public long getItemId(int position) {
            return getItem(position).componentKey.hashCode();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            RowHolder holder;
            if (convertView == null) {
                holder = createRow();
                convertView = holder.root;
                convertView.setTag(holder);
            } else {
                holder = (RowHolder) convertView.getTag();
            }

            AppEntry entry = getItem(position);
            List<String> selected = prefs.selectedComponents();
            int selectedIndex = selected.indexOf(entry.componentKey);
            boolean isSelected = selectedIndex >= 0;
            holder.root.setBackground(Ui.rounded(
                    isSelected ? Ui.SURFACE_RAISED : Ui.SURFACE,
                    Ui.dp(AppPickerActivity.this, 8)
            ));
            holder.appLabel.setText(entry.label);
            holder.activityLabel.setText(entry.activityLabel);
            holder.componentLabel.setVisibility(entry.isCarPlay() ? View.GONE : View.VISIBLE);
            holder.componentLabel.setText(entry.isFuel()
                    ? getString(R.string.fuel_tile_component_label)
                    : getString(
                    R.string.component_lines,
                    entry.componentName.getPackageName(),
                    entry.componentName.getClassName()
            ));
            bindIcon(holder, entry);
            holder.check.setOnCheckedChangeListener(null);
            holder.check.setChecked(isSelected);
            holder.check.setContentDescription(getString(
                    isSelected ? R.string.remove_app : R.string.add_app,
                    entry.label
            ));
            holder.check.setOnCheckedChangeListener((button, checked) -> {
                prefs.setComponentSelected(entry.componentKey, checked);
                refresh();
            });

            holder.up.setVisibility(isSelected && selectedIndex > 0 ? View.VISIBLE : View.INVISIBLE);
            holder.down.setVisibility(isSelected && selectedIndex < selected.size() - 1
                    ? View.VISIBLE : View.INVISIBLE);
            holder.up.setOnClickListener(view -> {
                prefs.moveSelected(entry.componentKey, -1);
                refresh();
            });
            holder.down.setOnClickListener(view -> {
                prefs.moveSelected(entry.componentKey, 1);
                refresh();
            });
            holder.iconButton.setVisibility(entry.isFuel() ? View.GONE : View.VISIBLE);
            if (!entry.isFuel()) {
                holder.iconButton.setText(prefs.customIcon(entry.componentKey) != null
                        ? R.string.custom_icon : R.string.icon);
                holder.iconButton.setOnClickListener(view -> showIconOptions(entry));
            } else {
                holder.iconButton.setOnClickListener(null);
            }
            holder.climateTransition.setOnCheckedChangeListener(null);
            boolean climateVisible = isSelected && !entry.isFuel();
            holder.climateTransition.setVisibility(climateVisible ? View.VISIBLE : View.GONE);
            holder.climateTransition.setEnabled(isSelected && !entry.isFuel());
            holder.climateTransition.setChecked(
                    climateVisible && prefs.isClimateTransitionEnabled(entry.componentKey));
            holder.climateTransition.setOnCheckedChangeListener((button, checked) -> {
                if (isSelected) {
                    prefs.setClimateTransitionEnabled(entry.componentKey, checked);
                }
            });
            return convertView;
        }

        private void bindIcon(RowHolder holder, AppEntry entry) {
            int targetPixels = Ui.dp(AppPickerActivity.this, 56);
            if (entry.isFuel()) {
                FuelTileDrawable fuel = new FuelTileDrawable(
                        getString(R.string.fuel_free_short),
                        getString(R.string.fuel_filled_short)
                );
                fuel.showPreview();
                holder.icon.setTag(entry.componentKey);
                holder.icon.setImageDrawable(fuel);
                holder.icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                return;
            }
            String loadKey = entry.componentKey + "|"
                    + prefs.customIcon(entry.componentKey) + "|" + targetPixels;
            holder.icon.setTag(loadKey);
            holder.icon.setImageDrawable(getPackageManager().getDefaultActivityIcon());
            holder.icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            requestIcon(holder.icon, loadKey, entry, targetPixels);
        }

        private void requestIcon(
                ImageView view,
                String loadKey,
                AppEntry entry,
                int targetPixels
        ) {
            List<IconSubscriber> subscribers = iconRequests.get(loadKey);
            if (subscribers == null) {
                subscribers = new ArrayList<>();
                iconRequests.put(loadKey, subscribers);
                startIconLoad(loadKey, entry, targetPixels);
            }
            for (IconSubscriber subscriber : subscribers) {
                if (subscriber.view.get() == view) {
                    return;
                }
            }
            subscribers.add(new IconSubscriber(view));
        }

        private void startIconLoad(String loadKey, AppEntry entry, int targetPixels) {
            try {
                loader.execute(() -> {
                    IconLoader.Result icon = null;
                    try {
                        icon = IconLoader.load(
                                getApplicationContext(),
                                prefs,
                                entry,
                                targetPixels
                        );
                    } catch (RuntimeException error) {
                        AppLog.warnRateLimited(
                                "picker-icon-" + entry.componentKey,
                                "App-picker icon load failed",
                                error
                        );
                    }
                    IconLoader.Result result = icon;
                    runOnUiThread(() -> finishIconLoad(loadKey, result));
                });
            } catch (RejectedExecutionException ignored) {
                // Activity teardown can race with a final adapter bind.
                iconRequests.remove(loadKey);
            }
        }

        private void finishIconLoad(String loadKey, IconLoader.Result icon) {
            List<IconSubscriber> subscribers = iconRequests.remove(loadKey);
            if (subscribers == null || icon == null || isFinishing() || isDestroyed()) {
                return;
            }
            for (IconSubscriber subscriber : subscribers) {
                ImageView view = subscriber.view.get();
                if (view == null || !loadKey.equals(view.getTag())) {
                    continue;
                }
                view.setImageDrawable(icon.drawable);
                view.setScaleType(icon.custom
                        ? ImageView.ScaleType.CENTER_CROP
                        : ImageView.ScaleType.FIT_CENTER);
            }
        }

        private RowHolder createRow() {
            RowHolder holder = new RowHolder();
            LinearLayout root = new LinearLayout(AppPickerActivity.this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(Ui.dp(AppPickerActivity.this, 14), Ui.dp(AppPickerActivity.this, 12),
                    Ui.dp(AppPickerActivity.this, 10), Ui.dp(AppPickerActivity.this, 10));
            holder.root = root;

            LinearLayout top = new LinearLayout(AppPickerActivity.this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            root.addView(top, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            ));

            holder.icon = new ImageView(AppPickerActivity.this);
            int iconSize = Ui.dp(AppPickerActivity.this, 56);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(iconSize, iconSize);
            iconParams.rightMargin = Ui.dp(AppPickerActivity.this, 14);
            top.addView(holder.icon, iconParams);

            LinearLayout labels = new LinearLayout(AppPickerActivity.this);
            labels.setOrientation(LinearLayout.VERTICAL);
            top.addView(labels, new LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
            ));
            holder.appLabel = Ui.heading(AppPickerActivity.this, "", 16);
            labels.addView(holder.appLabel);
            holder.activityLabel = Ui.text(AppPickerActivity.this, "", 13, Ui.TEXT_SECONDARY);
            labels.addView(holder.activityLabel);
            holder.componentLabel = Ui.text(AppPickerActivity.this, "", 10, Ui.TEXT_SECONDARY);
            holder.componentLabel.setMaxLines(2);
            labels.addView(holder.componentLabel);

            holder.check = new CheckBox(AppPickerActivity.this);
            top.addView(holder.check, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            ));

            LinearLayout actions = new LinearLayout(AppPickerActivity.this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            actionsParams.topMargin = Ui.dp(AppPickerActivity.this, 6);
            root.addView(actions, actionsParams);
            View spacer = new View(AppPickerActivity.this);
            actions.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
            holder.up = compactButton("↑");
            holder.down = compactButton("↓");
            holder.iconButton = Ui.button(AppPickerActivity.this, R.string.icon);
            holder.iconButton.setSingleLine(true);
            holder.iconButton.setMinWidth(Ui.dp(AppPickerActivity.this, 112));
            holder.iconButton.setMinimumWidth(Ui.dp(AppPickerActivity.this, 112));
            holder.iconButton.setPadding(
                    Ui.dp(AppPickerActivity.this, 12), 0,
                    Ui.dp(AppPickerActivity.this, 12), 0);
            actions.addView(holder.up, compactParams());
            actions.addView(holder.down, compactParams());
            LinearLayout.LayoutParams iconButtonParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Ui.dp(AppPickerActivity.this, 38)
            );
            iconButtonParams.leftMargin = Ui.dp(AppPickerActivity.this, 7);
            actions.addView(holder.iconButton, iconButtonParams);
            holder.climateTransition = new CheckBox(AppPickerActivity.this);
            holder.climateTransition.setText(R.string.climate_transition_enabled);
            holder.climateTransition.setTextColor(Ui.TEXT_SECONDARY);
            holder.climateTransition.setTextSize(12);
            holder.climateTransition.setSingleLine(true);
            holder.climateTransition.setPadding(Ui.dp(AppPickerActivity.this, 8), 0,
                    Ui.dp(AppPickerActivity.this, 0), 0);
            actions.addView(holder.climateTransition, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(AppPickerActivity.this, 38)));
            return holder;
        }

        private Button compactButton(String text) {
            Button button = Ui.button(AppPickerActivity.this, text);
            button.setTextSize(18);
            button.setPadding(0, 0, 0, 0);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            return button;
        }

        private LinearLayout.LayoutParams compactParams() {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    Ui.dp(AppPickerActivity.this, 42),
                    Ui.dp(AppPickerActivity.this, 38)
            );
            params.leftMargin = Ui.dp(AppPickerActivity.this, 7);
            return params;
        }
    }

    private static final class RowHolder {
        LinearLayout root;
        ImageView icon;
        TextView appLabel;
        TextView activityLabel;
        TextView componentLabel;
        CheckBox check;
        Button up;
        Button down;
        Button iconButton;
        CheckBox climateTransition;
    }
}
