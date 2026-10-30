(function () {
  'use strict';

  function items() {
    return Array.prototype.slice.call(document.querySelectorAll('[data-item]'))
      .filter(function (element) { return element.offsetParent !== null; });
  }

  function selected() {
    return document.querySelector('[data-item].is-selected');
  }

  function select(element) {
    var current = selected();
    if (current) { current.classList.remove('is-selected'); }
    if (element) {
      element.classList.add('is-selected');
      element.scrollIntoView({ block: 'nearest' });
    }
  }

  function move(step) {
    var list = items();
    if (!list.length) { return; }
    var index = list.indexOf(selected());
    var next = index === -1 ? (step > 0 ? 0 : list.length - 1) : Math.max(0, Math.min(list.length - 1, index + step));
    select(list[next]);
  }

  function click(selector) {
    var current = selected();
    var scope = current || document;
    var button = scope.querySelector(selector);
    if (button) { button.click(); }
  }

  function typing(event) {
    var tag = event.target && event.target.tagName;
    return tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT';
  }

  document.addEventListener('keydown', function (event) {
    if (event.metaKey || event.ctrlKey || event.altKey) { return; }
    if (event.key === 'Escape' && typing(event)) { event.target.blur(); return; }
    if (typing(event)) { return; }
    switch (event.key) {
      case 'j': move(1); break;
      case 'k': move(-1); break;
      case 'Enter': click('[data-primary]'); break;
      case 'c': click('.js-continue'); break;
      case 'a': click('.js-approve'); break;
      case 'd':
        var input = selected() && selected().querySelector('.js-answer');
        if (input) { event.preventDefault(); input.focus(); }
        break;
      case '/':
        var search = document.getElementById('search');
        if (search) { event.preventDefault(); search.focus(); }
        break;
      default: return;
    }
  });

  function applyFilter() {
    var field = document.getElementById('search');
    var query = field ? field.value.trim().toLowerCase() : '';
    items().forEach(function (element) { element.hidden = false; });
    if (!query) { return; }
    Array.prototype.slice.call(document.querySelectorAll('[data-item]')).forEach(function (element) {
      element.hidden = element.textContent.toLowerCase().indexOf(query) === -1;
    });
  }

  var searchField = document.getElementById('search');
  if (searchField) { searchField.addEventListener('input', applyFilter); }

  function updateTitle() {
    var open = document.querySelector('#counts [data-open]');
    if (open) { document.title = '(' + open.getAttribute('data-open') + ') Worklog'; }
  }

  document.body.addEventListener('htmx:afterSettle', function () { updateTitle(); applyFilter(); });
  document.body.addEventListener('htmx:sseMessage', function () { setTimeout(updateTitle, 0); });
})();
