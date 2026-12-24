import shutil

import pytest

from check_app_store import LIMITS, LISTING, problems


@pytest.fixture
def listing(tmp_path):
    return shutil.copytree(LISTING, tmp_path / 'app-store')


def test_the_listing_is_ready():
    assert problems(LISTING) == []


@pytest.mark.parametrize('name', LIMITS)
def test_a_missing_empty_or_long_file_is_reported(listing, name):
    file, limit = listing / name, LIMITS[name][0]
    text = file.read_text(encoding='utf-8')
    file.write_text(text + 'x' * (limit + 1 - len(text)), encoding='utf-8')
    assert any(name in p and 'limit' in p for p in problems(listing))
    file.write_text('\n')
    assert any(name in p and 'empty' in p for p in problems(listing))
    file.unlink()
    assert any(name in p and 'missing' in p for p in problems(listing))


@pytest.mark.parametrize('name', ['keywords.txt', 'review-notes.txt'])
def test_apple_counts_these_in_bytes(listing, name):
    (listing / name).write_text('é' * (LIMITS[name][0] // 2 + 1), encoding='utf-8')
    assert any(name in p and 'limit' in p for p in problems(listing))


@pytest.mark.parametrize('phrase', ['IndicVoices', 'AI4Bharat', 'CC BY 4.0', 'Nobody has listened to every'])
def test_the_description_keeps_the_credit_and_the_warning(listing, phrase):
    file = listing / 'description.txt'
    file.write_text(file.read_text(encoding='utf-8').replace(phrase, ''), encoding='utf-8')
    assert any(phrase in p for p in problems(listing))
