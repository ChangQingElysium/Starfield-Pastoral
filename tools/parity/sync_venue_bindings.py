"""Restore reviewed semantic metadata after a WorldEdit or festival authoring export."""
import argparse

import nbtlib

from query_source_tiles import CATALOG, ROOT
from source_tile_providers import load_objects


# Each set describes a known use in this venue. Generic models in other venues may serve other roles.
VENUES = {
    'egg_festival_town': ('small_hooped_barrel','wide_hooped_barrel','tall_hooped_barrel','flower_bowl'),
    'flower_dance_forest': ('flower_tub','large_flower_tub','flower_bowl','small_hooped_barrel','wide_hooped_barrel',
                            'tall_hooped_barrel','grass_block','dark_grass_block'),
    'luau_beach': ('small_hooped_barrel','flower_tub','festival_torch'),
    'spirit_eve_town': ('grave_stone','pumpkin_lantern','maze_spider','wide_hooped_barrel'),
    'squid_fest_beach': ('squid_fest_pavilion','squid_fest_requirement_poster','squid_fest_promo_poster'),
    'desert_festival': (),
}


def run(check):
    objects = load_objects(CATALOG)
    folder = ROOT/'src/main/resources/data/stardewcraft/structures/festivals'
    differences = []
    for name, keys in VENUES.items():
        files = [folder/(name+'.schem')]
        even = folder/(name+'_even.schem')
        if even.exists():
            files.append(even)
        for path in files:
            file = nbtlib.load(path)
            root = file.get('Schematic',file)
            palette = root.get('Blocks',root)['Palette']
            names = {s.partition('[')[0] for s in palette}
            expected = {objects[k]['target']['block']:k for k in keys if objects[k]['target']['block'] in names}
            states = {}
            if name == 'desert_festival':
                for k,obj in objects.items():
                    state = obj['target'].get('state','')
                    if state in palette and any('Desert-Festival' in p.get('maps',[]) for p in obj['patterns']):
                        if state in states:
                            raise ValueError(f'Ambiguous state {state}: {states[state]} / {k}')
                        states[state] = k
            meta = root.setdefault('Metadata',nbtlib.Compound())
            dirty = False
            for tag, entries in [('StardewSourceBlocks',expected),('StardewSourceStates',states)]:
                saved = dict(meta.get(tag,{}))
                # A data pack or model update can select another target for the same authoring identity.
                # Keep earlier palette IDs if they are still used and retain independent hand-authored entries.
                updated = {k:v for k,v in saved.items() if k in (palette if tag=='StardewSourceStates' else names)}
                updated.update(entries)
                if saved != updated:
                    differences.append((path.name,tag))
                    meta[tag] = nbtlib.Compound({k:nbtlib.String(v) for k,v in updated.items()})
                    dirty = True
            if dirty and not check:
                file.save()
    if check and differences:
        raise SystemExit(f'Venue binding metadata needs refresh: {differences}')
    print(f'{len(differences)} venue metadata groups changed')


if __name__=='__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true')
    run(parser.parse_args().check)
