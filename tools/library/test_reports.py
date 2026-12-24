import pytest

import reports


def test_old_and_new_reports():
    old = 'guftagu-recordings 1\nx1 hard 1/3 words\nx2 - 0/0 -'
    new = 'guftagu-recordings 1\nx1 easy 3/3 -\nx2 - 0/0 cut read\nx3 right 2/3 - talking'
    all = reports.read([old, new])
    assert all['x1'] == [('hard', 1, 3, 'words', None), ('easy', 3, 3, '-', None)]
    assert all['x2'][1] == ('-', 0, 0, 'cut', 'read') and all['x3'][0][4] == 'talking'


def test_nonsense_is_refused():
    for bad in ('hello', 'guftagu-recordings 1\nx1 easy 1/2 - loud', 'guftagu-recordings 1\nx1 easy 1/2 rubbish'):
        with pytest.raises(ValueError):
            reports.read([bad])


def test_what_is_printed(tmp_path, monkeypatch, capsys):
    f = tmp_path / 'r.txt'
    f.write_text('guftagu-recordings 1\na right 1/1 - talking\nb right 1/1 slow read')
    monkeypatch.setattr('sys.argv', ['reports.py', str(f)])
    reports.main()
    assert capsys.readouterr().out.splitlines()[:5] == ['# Reported as faulty', 'b slow x1', '# How they sounded, most read out first', 'b read x1', 'a talking x1']
